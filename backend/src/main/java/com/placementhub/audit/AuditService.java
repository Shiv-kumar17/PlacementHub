package com.placementhub.audit;

import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Public entry point of the audit module. Other modules record events only through this class. */
@Service
public class AuditService {

    private final AuditEventRepository repository;
    private final Clock clock;

    public AuditService(AuditEventRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    /** Runs in its own transaction so an audit record survives a rollback of the caller. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(Long userId, AuditAction action) {
        repository.save(new AuditEvent(userId, action, clock.instant()));
    }
}
