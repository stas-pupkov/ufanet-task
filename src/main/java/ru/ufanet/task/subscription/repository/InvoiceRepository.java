package ru.ufanet.task.subscription.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.ufanet.task.subscription.domain.Invoice;

import java.util.UUID;

public interface InvoiceRepository extends JpaRepository<Invoice, UUID> {
}
