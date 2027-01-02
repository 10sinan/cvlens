package com.cvlens.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.cvlens.model.AuditLog;
import com.cvlens.repository.AuditLogRepository;

class AuditServiceTest {

    private final AuditLogRepository logs = mock(AuditLogRepository.class);
    private final AuditService service = new AuditService(logs);

    @Test
    void actorActionAndTimeAreSaved() {
        service.log("ik@example.com", "İlan yayımladı");

        ArgumentCaptor<AuditLog> saved = ArgumentCaptor.forClass(AuditLog.class);
        verify(logs).save(saved.capture());
        assertThat(saved.getValue().getActor()).isEqualTo("ik@example.com");
        assertThat(saved.getValue().getAction()).isEqualTo("İlan yayımladı");
        assertThat(saved.getValue().getCreatedAt()).isNotNull();
    }

    @Test
    void latestLogsComeFromRepository() {
        List<AuditLog> latest = List.of(new AuditLog("a", "b"));
        when(logs.findTop200ByOrderByIdDesc()).thenReturn(latest);

        assertThat(service.latest()).isEqualTo(latest);
    }
}
