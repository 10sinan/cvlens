package com.cvlens.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cvlens.model.AuditLog;
import com.cvlens.repository.AuditLogRepository;

/** Önemli işlemlerin kaydı; yönetici sayfasında gösterilir. */
@Service
public class AuditService {

    private final AuditLogRepository logs;

    public AuditService(AuditLogRepository logs) {
        this.logs = logs;
    }

    @Transactional
    public void log(String actor, String action) {
        logs.save(new AuditLog(actor, action));
    }

    /** Son 200 işlem, en yenisi önce. */
    @Transactional(readOnly = true)
    public List<AuditLog> latest() {
        return logs.findTop200ByOrderByIdDesc();
    }
}
