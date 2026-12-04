package it.maurizioc.marf.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "commission_queue_lock")
public class CommissionQueueLock {

    @Id
    private Long id;

    protected CommissionQueueLock() {
    }

    public CommissionQueueLock(Long id) {
        this.id = id;
    }

    public Long getId() {
        return id;
    }
}
