package com.settleup.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.settleup.entity.NotificationLog;

public interface NotificationLogRepository extends JpaRepository<NotificationLog, Long> {

    List<NotificationLog> findAllByRecipientEmailOrderByCreatedAtDesc(String recipientEmail);
}
