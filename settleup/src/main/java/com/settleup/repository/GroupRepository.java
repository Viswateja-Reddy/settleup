package com.settleup.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.settleup.entity.Group;

public interface GroupRepository extends JpaRepository<Group, Long> {
}