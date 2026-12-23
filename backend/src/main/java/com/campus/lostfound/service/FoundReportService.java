package com.campus.lostfound.service;

import java.util.List;
import java.util.Locale;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import com.campus.lostfound.dto.FoundReportRequest;
import com.campus.lostfound.dto.FoundReportResponse;
import com.campus.lostfound.dto.ReportStatusUpdateRequest;
import com.campus.lostfound.entity.FoundReport;
import com.campus.lostfound.entity.FoundReportStatus;
import com.campus.lostfound.entity.Item;
import com.campus.lostfound.entity.ItemStatus;
import com.campus.lostfound.entity.Role;
import com.campus.lostfound.entity.User;
import com.campus.lostfound.exception.ConflictException;
import com.campus.lostfound.exception.ResourceNotFoundException;
import com.campus.lostfound.repository.FoundReportRepository;
import com.campus.lostfound.repository.ItemRepository;
import com.campus.lostfound.repository.UserRepository;

@Service
public class FoundReportService {

    private final FoundReportRepository foundReportRepository;
    private final ItemRepository itemRepository;
    private final UserRepository userRepository;
    private final FileStorageService fileStorageService;

    public FoundReportService(
            FoundReportRepository foundReportRepository,
            ItemRepository itemRepository,
            UserRepository userRepository,
            FileStorageService fileStorageService) {
        this.foundReportRepository = foundReportRepository;
        this.itemRepository = itemRepository;
        this.userRepository = userRepository;
        this.fileStorageService = fileStorageService;
    }

    @Transactional
    public FoundReportResponse create(FoundReportRequest request, String authenticatedUsername) {
        User reporter = getCurrentUser(authenticatedUsername);

        Item item = new Item();
        applyItemFields(item, request);
        item.setStatus(ItemStatus.FOUND);
        Item savedItem = itemRepository.save(item);

        FoundReport report = new FoundReport();
        report.setItem(savedItem);
        report.setReporter(reporter);
        report.setFoundLocation(request.getFoundLocation().trim());
        report.setFoundDate(request.getFoundDate());
        report.setReportStatus(FoundReportStatus.ACTIVE);

        FoundReport savedReport = foundReportRepository.save(report);
        return FoundReportResponse.from(savedReport);
    }

    @Transactional(readOnly = true)
    public List<FoundReportResponse> findAll() {
        return foundReportRepository.findAllWithDetails().stream()
                .map(FoundReportResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<FoundReportResponse> findMine(String authenticatedUsername) {
        User currentUser = getCurrentUser(authenticatedUsername);
        return foundReportRepository.findByReporterIdWithDetails(currentUser.getId()).stream()
                .map(FoundReportResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public FoundReportResponse findById(Long id) {
        FoundReport report = foundReportRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException("Found report not found."));
        return FoundReportResponse.from(report);
    }

    @Transactional
    public FoundReportResponse update(Long id, FoundReportRequest request, String authenticatedUsername) {
        User currentUser = getCurrentUser(authenticatedUsername);
        FoundReport report = foundReportRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException("Found report not found."));
        ensureOwnerOrAdmin(report.getReporter().getId(), currentUser);

        applyItemFields(report.getItem(), request);
        report.setFoundLocation(request.getFoundLocation().trim());
        report.setFoundDate(request.getFoundDate());

        itemRepository.save(report.getItem());
        FoundReport saved = foundReportRepository.save(report);
        return FoundReportResponse.from(saved);
    }

    @Transactional
    public FoundReportResponse updateStatus(Long id, ReportStatusUpdateRequest request, String authenticatedUsername) {
        User currentUser = getCurrentUser(authenticatedUsername);
        if (currentUser.getRole() != Role.ADMIN) {
            throw new AccessDeniedException("Only administrators can update report status.");
        }
        FoundReport report = foundReportRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException("Found report not found."));

        FoundReportStatus newReportStatus = parseEnum(FoundReportStatus.class, request.getReportStatus(), "Invalid found report status.");
        report.setReportStatus(newReportStatus);

        if (request.getItemStatus() != null && !request.getItemStatus().isBlank()) {
            ItemStatus newItemStatus = parseEnum(ItemStatus.class, request.getItemStatus(), "Invalid item status.");
            report.getItem().setStatus(newItemStatus);
            itemRepository.save(report.getItem());
        }

        return FoundReportResponse.from(foundReportRepository.save(report));
    }

    @Transactional
    public FoundReportResponse uploadImage(Long id, MultipartFile file, String authenticatedUsername) {
        User currentUser = getCurrentUser(authenticatedUsername);
        FoundReport report = foundReportRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException("Found report not found."));
        ensureOwnerOrAdmin(report.getReporter().getId(), currentUser);

        String oldFilename = report.getItem().getImagePath();
        String newFilename = fileStorageService.storeImage(file);
        registerRollbackCleanup(newFilename);

        try {
            report.getItem().setImagePath(newFilename);
            itemRepository.saveAndFlush(report.getItem());
            if (oldFilename != null && !oldFilename.isBlank() && !oldFilename.equals(newFilename)) {
                registerCommitCleanup(oldFilename);
            }
            return FoundReportResponse.from(report);
        } catch (RuntimeException ex) {
            fileStorageService.deleteQuietly(newFilename);
            throw ex;
        }
    }

    @Transactional
    public void delete(Long id, String authenticatedUsername) {
        User currentUser = getCurrentUser(authenticatedUsername);
        FoundReport report = foundReportRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException("Found report not found."));
        ensureOwnerOrAdmin(report.getReporter().getId(), currentUser);

        if (foundReportRepository.countReferencingClaims(id) > 0
                || foundReportRepository.countReferencingMatches(id) > 0) {
            throw new ConflictException(
                    "This found report cannot be deleted because it is referenced by existing claims or match records. An administrator may close it instead.");
        }

        String imageFilename = report.getItem().getImagePath();
        Item item = report.getItem();

        foundReportRepository.delete(report);
        foundReportRepository.flush();
        itemRepository.delete(item);
        itemRepository.flush();

        if (imageFilename != null && !imageFilename.isBlank()) {
            registerCommitCleanup(imageFilename);
        }
    }

    private User getCurrentUser(String username) {
        return userRepository.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new AccessDeniedException("Authenticated user account not found."));
    }

    private void ensureOwnerOrAdmin(Long ownerId, User currentUser) {
        boolean isOwner = ownerId != null && ownerId.equals(currentUser.getId());
        boolean isAdmin = currentUser.getRole() == Role.ADMIN;
        if (!isOwner && !isAdmin) {
            throw new AccessDeniedException("You can only modify your own reports.");
        }
    }

    private void applyItemFields(Item item, FoundReportRequest request) {
        item.setItemName(request.getItemName().trim());
        item.setCategory(request.getCategory().trim().toUpperCase(Locale.ROOT));
        item.setDescription(request.getDescription().trim());
        item.setColor(blankToNull(request.getColor()));
        item.setBrand(blankToNull(request.getBrand()));
        item.setIdentificationDetails(blankToNull(request.getIdentificationDetails()));
    }

    private void registerRollbackCleanup(String newFilename) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    fileStorageService.deleteQuietly(newFilename);
                }
            }
        });
    }

    private void registerCommitCleanup(String oldFilename) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            fileStorageService.deleteQuietly(oldFilename);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                fileStorageService.deleteQuietly(oldFilename);
            }
        });
    }

    private <E extends Enum<E>> E parseEnum(Class<E> enumType, String raw, String errorMsg) {
        try {
            return Enum.valueOf(enumType, raw.trim().toUpperCase(Locale.ROOT));
        } catch (Exception ex) {
            throw new IllegalArgumentException(errorMsg);
        }
    }

    private String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
