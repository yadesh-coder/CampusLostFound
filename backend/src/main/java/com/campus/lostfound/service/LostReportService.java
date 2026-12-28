package com.campus.lostfound.service;

import java.util.List;
import java.util.Locale;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import com.campus.lostfound.dto.LostReportRequest;
import com.campus.lostfound.dto.LostReportResponse;
import com.campus.lostfound.dto.ReportStatusUpdateRequest;
import com.campus.lostfound.entity.Item;
import com.campus.lostfound.entity.ItemStatus;
import com.campus.lostfound.entity.LostReport;
import com.campus.lostfound.entity.LostReportStatus;
import com.campus.lostfound.entity.Role;
import com.campus.lostfound.entity.User;
import com.campus.lostfound.exception.ConflictException;
import com.campus.lostfound.exception.ResourceNotFoundException;
import com.campus.lostfound.repository.ItemRepository;
import com.campus.lostfound.repository.LostReportRepository;
import com.campus.lostfound.repository.UserRepository;

@Service
public class LostReportService {

    private final LostReportRepository lostReportRepository;
    private final ItemRepository itemRepository;
    private final UserRepository userRepository;
    private final FileStorageService fileStorageService;

    public LostReportService(
            LostReportRepository lostReportRepository,
            ItemRepository itemRepository,
            UserRepository userRepository,
            FileStorageService fileStorageService) {
        this.lostReportRepository = lostReportRepository;
        this.itemRepository = itemRepository;
        this.userRepository = userRepository;
        this.fileStorageService = fileStorageService;
    }

    @Transactional
    public LostReportResponse create(LostReportRequest request, String authenticatedUsername) {
        User reporter = getCurrentUser(authenticatedUsername);

        Item item = new Item();
        applyItemFields(item, request);
        item.setStatus(ItemStatus.LOST);
        Item savedItem = itemRepository.save(item);

        LostReport report = new LostReport();
        report.setItem(savedItem);
        report.setReporter(reporter);
        report.setLostLocation(request.getLostLocation().trim());
        report.setLostDate(request.getLostDate());
        report.setReportStatus(LostReportStatus.ACTIVE);

        LostReport savedReport = lostReportRepository.save(report);
        return LostReportResponse.from(savedReport);
    }

    @Transactional(readOnly = true)
    public List<LostReportResponse> findAll() {
        return lostReportRepository.findAllWithDetails().stream()
                .map(LostReportResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<LostReportResponse> findMine(String authenticatedUsername) {
        User currentUser = getCurrentUser(authenticatedUsername);
        return lostReportRepository.findByReporterIdWithDetails(currentUser.getId()).stream()
                .map(LostReportResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public LostReportResponse findById(Long id) {
        LostReport report = lostReportRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException("Lost report not found."));
        return LostReportResponse.from(report);
    }

    @Transactional
    public LostReportResponse update(Long id, LostReportRequest request, String authenticatedUsername) {
        User currentUser = getCurrentUser(authenticatedUsername);
        LostReport report = lostReportRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException("Lost report not found."));
        ensureOwnerOrAdmin(report.getReporter().getId(), currentUser);

        applyItemFields(report.getItem(), request);
        report.setLostLocation(request.getLostLocation().trim());
        report.setLostDate(request.getLostDate());

        itemRepository.save(report.getItem());
        LostReport saved = lostReportRepository.save(report);
        return LostReportResponse.from(saved);
    }

    @Transactional
    public LostReportResponse updateStatus(Long id, ReportStatusUpdateRequest request, String authenticatedUsername) {
        User currentUser = getCurrentUser(authenticatedUsername);
        if (currentUser.getRole() != Role.ADMIN) {
            throw new AccessDeniedException("Only administrators can update report status.");
        }
        LostReport report = lostReportRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException("Lost report not found."));

        LostReportStatus newReportStatus = parseEnum(LostReportStatus.class, request.getReportStatus(), "Invalid lost report status.");
        report.setReportStatus(newReportStatus);

        if (request.getItemStatus() != null && !request.getItemStatus().isBlank()) {
            ItemStatus newItemStatus = parseEnum(ItemStatus.class, request.getItemStatus(), "Invalid item status.");
            report.getItem().setStatus(newItemStatus);
            itemRepository.save(report.getItem());
        }

        return LostReportResponse.from(lostReportRepository.save(report));
    }

    @Transactional
    public LostReportResponse uploadImage(Long id, MultipartFile file, String authenticatedUsername) {
        User currentUser = getCurrentUser(authenticatedUsername);
        LostReport report = lostReportRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException("Lost report not found."));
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
            return LostReportResponse.from(report);
        } catch (RuntimeException ex) {
            fileStorageService.deleteQuietly(newFilename);
            throw ex;
        }
    }

    @Transactional
    public void delete(Long id, String authenticatedUsername) {
        User currentUser = getCurrentUser(authenticatedUsername);
        LostReport report = lostReportRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException("Lost report not found."));
        ensureOwnerOrAdmin(report.getReporter().getId(), currentUser);

        if (lostReportRepository.countReferencingClaims(id) > 0
                || lostReportRepository.countReferencingMatches(id) > 0) {
            throw new ConflictException(
                    "This lost report cannot be deleted because it is referenced by existing claims or match records. An administrator may close it instead.");
        }

        String imageFilename = report.getItem().getImagePath();
        Item item = report.getItem();

        lostReportRepository.delete(report);
        lostReportRepository.flush();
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

    private void applyItemFields(Item item, LostReportRequest request) {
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
