package com.learningplatform.bootstrap.storage;

import com.learningplatform.commerce.api.LessonPassPlan;
import com.learningplatform.commerce.api.PurchaseId;
import com.learningplatform.commerce.api.PurchaseItem;
import com.learningplatform.commerce.api.PaymentMethod;
import com.learningplatform.commerce.domain.Purchase;
import com.learningplatform.commerce.infrastructure.JdbcLessonPassPrices;
import com.learningplatform.commerce.infrastructure.JdbcPurchaseRepository;
import com.learningplatform.sharedkernel.Money;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;
import com.learningplatform.sharedkernel.UserId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Purchases in PostgreSQL (SRS 10.3, 12.3, FR-050, FR-068, FR-070, FR-072). */
class PostgresCommerceStorageTest {

    private static final Instant NOW = Instant.parse("2026-03-01T08:00:00Z");

    private final JdbcPurchaseRepository purchases = new JdbcPurchaseRepository(TestDatabase.jdbc());
    private final UserId student = UserId.generate();
    private final ResourceRef guide = new ResourceRef(ResourceType.PREMIUM_GUIDE, UUID.randomUUID());

    @BeforeEach
    void startEmpty() {
        TestDatabase.reset();
    }

    private Purchase purchase(UserId buyer) {
        return new Purchase(PurchaseId.generate(), buyer, guide, Money.of(5000, "UGX"), PaymentMethod.MOBILE_MONEY, NOW);
    }

    @Test
    void aNewPurchaseComesBackWithEveryField() {
        Purchase purchase = purchase(student);

        purchases.save(purchase);

        assertThat(purchases.findById(purchase.id())).get().usingRecursiveComparison().isEqualTo(purchase);
    }

    @Test
    void aLessonPassPurchaseComesBackWithItsPlan() { // A-52
        Purchase pass = new Purchase(PurchaseId.generate(), student, PurchaseItem.of(LessonPassPlan.MONTHLY),
                Money.of(25000, "UGX"), PaymentMethod.MOBILE_MONEY, NOW);

        purchases.save(pass);

        assertThat(purchases.findById(pass.id())).get().usingRecursiveComparison().isEqualTo(pass);
    }

    @Test
    void aPassPriceAnAdministratorSetIsKeptAndTheOthersStayStandard() { // A-52
        JdbcLessonPassPrices prices = new JdbcLessonPassPrices(TestDatabase.jdbc());

        prices.change(LessonPassPlan.WEEKLY, Money.of(7000, "UGX"));
        prices.change(LessonPassPlan.WEEKLY, Money.of(7500, "UGX"));

        assertThat(prices.priceOf(LessonPassPlan.WEEKLY)).isEqualTo(Money.of(7500, "UGX"));
        assertThat(prices.priceOf(LessonPassPlan.DAILY)).isEqualTo(Money.of(1500, "UGX"));
    }

    /** SRS 12.3: the payment state is kept at every step, including a refund (FR-072). */
    @Test
    void thePaymentStateIsKept() {
        Purchase purchase = purchase(student);
        purchases.save(purchase);

        purchase.recordTransaction("MM-1", NOW.plusSeconds(10));
        purchases.save(purchase);
        assertThat(purchases.findById(purchase.id())).get().usingRecursiveComparison().isEqualTo(purchase);

        purchase.complete(NOW.plusSeconds(20));
        purchases.save(purchase);
        assertThat(purchases.findById(purchase.id())).get().usingRecursiveComparison().isEqualTo(purchase);

        purchase.refund(NOW.plusSeconds(30));
        purchases.save(purchase);
        assertThat(purchases.findById(purchase.id())).get().usingRecursiveComparison().isEqualTo(purchase);
        assertThat(purchases.findAll()).hasSize(1);
    }

    @Test
    void purchasesAreFoundByBuyer() {
        Purchase first = purchase(student);
        Purchase second = purchase(student);
        purchases.save(first);
        purchases.save(second);
        purchases.save(purchase(UserId.generate()));

        assertThat(purchases.findByBuyer(student)).usingRecursiveFieldByFieldElementComparator()
                .containsExactlyInAnyOrder(first, second);
        assertThat(purchases.findAll()).hasSize(3);
    }

    @Test
    void aPurchaseIsFoundByItsTransactionReference() {
        Purchase purchase = purchase(student);
        purchase.recordTransaction("MM-1", NOW);
        purchases.save(purchase);
        purchases.save(purchase(student));

        assertThat(purchases.findByTransactionReference("MM-1")).get().usingRecursiveComparison().isEqualTo(purchase);
        assertThat(purchases.findByTransactionReference("MM-2")).isEmpty();
    }

    /** FR-070: a transaction reference pays for one purchase only, even if two confirmations race. */
    @Test
    void aTransactionReferencePaysForOnePurchaseOnly() {
        Purchase first = purchase(student);
        first.recordTransaction("MM-1", NOW);
        purchases.save(first);
        Purchase second = purchase(student);
        second.recordTransaction("MM-1", NOW);

        assertThatThrownBy(() -> purchases.save(second)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void anUnknownIdFindsNothing() {
        assertThat(purchases.findById(PurchaseId.generate())).isEmpty();
    }
}
