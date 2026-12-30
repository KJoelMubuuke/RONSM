package com.learningplatform.commerce.infrastructure;

import com.learningplatform.commerce.api.LessonPassPlan;
import com.learningplatform.commerce.api.PurchaseId;
import com.learningplatform.commerce.api.PurchaseItem;
import com.learningplatform.commerce.application.port.PurchaseRepository;
import com.learningplatform.commerce.api.PaymentMethod;
import com.learningplatform.commerce.domain.PaymentStatus;
import com.learningplatform.commerce.domain.Purchase;
import com.learningplatform.sharedkernel.Money;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;
import com.learningplatform.sharedkernel.UserId;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Currency;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Purchases in PostgreSQL, table {@code commerce.purchase}. The transaction reference is unique, so a
 * payment can never pay for two purchases, even when two confirmations arrive together (FR-070).
 */
public final class JdbcPurchaseRepository implements PurchaseRepository {

    private static final RowMapper<Purchase> PURCHASE = (row, number) -> Purchase.restore(
            new PurchaseId(row.getObject("id", UUID.class)),
            new UserId(row.getObject("buyer_id", UUID.class)),
            itemOf(row.getString("resource_type"), row.getObject("resource_id", UUID.class), row.getString("lesson_pass")),
            new Money(row.getBigDecimal("price_amount"), Currency.getInstance(row.getString("price_currency"))),
            PaymentMethod.valueOf(row.getString("payment_method")),
            row.getObject("initiated_at", OffsetDateTime.class).toInstant(),
            PaymentStatus.valueOf(row.getString("status")),
            Optional.ofNullable(row.getString("transaction_reference")),
            row.getObject("updated_at", OffsetDateTime.class).toInstant(),
            Optional.ofNullable(row.getObject("completed_at", OffsetDateTime.class)).map(OffsetDateTime::toInstant));

    private final JdbcClient jdbc;

    public JdbcPurchaseRepository(JdbcClient jdbc) {
        this.jdbc = Objects.requireNonNull(jdbc);
    }

    @Override
    public void save(Purchase purchase) {
        jdbc.sql("""
                        insert into commerce.purchase (id, buyer_id, resource_type, resource_id, lesson_pass, price_amount, price_currency,
                                                       payment_method, status, transaction_reference, initiated_at,
                                                       updated_at, completed_at)
                        values (:id, :buyer, :resourceType, :resourceId, :lessonPass, :priceAmount, :priceCurrency,
                                :method, :status, :reference, :initiatedAt, :updatedAt, :completedAt)
                        on conflict (id) do update set
                            buyer_id = excluded.buyer_id, resource_type = excluded.resource_type,
                            resource_id = excluded.resource_id, lesson_pass = excluded.lesson_pass,
                            price_amount = excluded.price_amount,
                            price_currency = excluded.price_currency, payment_method = excluded.payment_method,
                            status = excluded.status, transaction_reference = excluded.transaction_reference,
                            initiated_at = excluded.initiated_at, updated_at = excluded.updated_at,
                            completed_at = excluded.completed_at""")
                .param("id", purchase.id().value())
                .param("buyer", purchase.buyer().value())
                .param("resourceType", resource(purchase).map(ref -> ref.type().name()).orElse(null))
                .param("resourceId", resource(purchase).map(ResourceRef::id).orElse(null))
                .param("lessonPass", purchase.item() instanceof PurchaseItem.LessonPassItem pass ? pass.plan().name() : null)
                .param("priceAmount", purchase.price().amount())
                .param("priceCurrency", purchase.price().currency().getCurrencyCode())
                .param("method", purchase.method().name())
                .param("status", purchase.status().name())
                .param("reference", purchase.transactionReference().orElse(null))
                .param("initiatedAt", utc(purchase.initiatedAt()))
                .param("updatedAt", utc(purchase.updatedAt()))
                .param("completedAt", purchase.completedAt().map(JdbcPurchaseRepository::utc).orElse(null))
                .update();
    }

    @Override
    public Optional<Purchase> findById(PurchaseId id) {
        return jdbc.sql("select * from commerce.purchase where id = :id").param("id", id.value()).query(PURCHASE).optional();
    }

    @Override
    public List<Purchase> findByBuyer(UserId buyer) {
        return jdbc.sql("select * from commerce.purchase where buyer_id = :buyer")
                .param("buyer", buyer.value()).query(PURCHASE).list();
    }

    @Override
    public Optional<Purchase> findByTransactionReference(String reference) {
        return jdbc.sql("select * from commerce.purchase where transaction_reference = :reference")
                .param("reference", reference).query(PURCHASE).optional();
    }

    @Override
    public List<Purchase> findAll() {
        return jdbc.sql("select * from commerce.purchase").query(PURCHASE).list();
    }

    private static PurchaseItem itemOf(String resourceType, UUID resourceId, String lessonPass) {
        return lessonPass != null
                ? PurchaseItem.of(LessonPassPlan.valueOf(lessonPass))
                : PurchaseItem.of(new ResourceRef(ResourceType.valueOf(resourceType), resourceId));
    }

    private static Optional<ResourceRef> resource(Purchase purchase) {
        return purchase.item() instanceof PurchaseItem.ResourceItem bought ? Optional.of(bought.resource()) : Optional.empty();
    }

    private static OffsetDateTime utc(Instant instant) {
        return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
