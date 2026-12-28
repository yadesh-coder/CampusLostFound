package com.campus.lostfound.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.campus.lostfound.entity.Item;
import com.campus.lostfound.entity.ItemStatus;

public interface ItemRepository extends JpaRepository<Item, Long> {

    long countByStatus(ItemStatus status);
}
