package com.settleup.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.settleup.entity.GroupMember;

public interface GroupMemberRepository
        extends JpaRepository<GroupMember, Long> {

    boolean existsByGroup_IdAndUser_Id(Long groupId, Long userId);

    Optional<GroupMember> findByGroup_IdAndUser_Id(
            Long groupId, Long userId);

    List<GroupMember> findAllByGroup_Id(Long groupId);

    List<GroupMember> findAllByUser_Id(Long userId);

    Page<GroupMember> findAllByUser_Id(Long userId, Pageable pageable);
}