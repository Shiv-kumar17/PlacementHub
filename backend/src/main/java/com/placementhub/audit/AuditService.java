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

    /**
     * Joins the caller's transaction (or starts one if there is none).
     *
     * <p>Deliberately NOT {@code REQUIRES_NEW}: when the caller has just inserted the user
     * (registration), a separate transaction would wait on the foreign key to that
     * uncommitted row while the caller waits for this method, causing a lock-wait timeout.
     * Joining also means an event is only kept if the action it describes was committed.
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public void record(Long userId, AuditAction action) {
        repository.save(new AuditEvent(userId, action, clock.instant()));
    }
}
