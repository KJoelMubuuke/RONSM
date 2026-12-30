package com.learningplatform.commerce.infrastructure;

import com.learningplatform.commerce.api.LessonPassPlan;
import com.learningplatform.commerce.application.port.LessonPassPrices;
import com.learningplatform.sharedkernel.Money;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.Currency;
import java.util.Objects;

/** Lesson pass prices in PostgreSQL, table {@code commerce.lesson_pass_price}; a missing row means the standard price. */
public final class JdbcLessonPassPrices implements LessonPassPrices {

    private final JdbcClient jdbc;

    public JdbcLessonPassPrices(JdbcClient jdbc) {
        this.jdbc = Objects.requireNonNull(jdbc);
    }

    @Override
    public Money priceOf(LessonPassPlan plan) {
        return jdbc.sql("select price_amount, price_currency from commerce.lesson_pass_price where plan = :plan")
                .param("plan", plan.name())
                .query((row, number) -> new Money(row.getBigDecimal("price_amount"),
                        Currency.getInstance(row.getString("price_currency"))))
                .optional()
                .orElse(plan.standardPrice());
    }

    @Override
    public void change(LessonPassPlan plan, Money price) {
        jdbc.sql("""
                        insert into commerce.lesson_pass_price (plan, price_amount, price_currency)
                        values (:plan, :amount, :currency)
                        on conflict (plan) do update set
                            price_amount = excluded.price_amount, price_currency = excluded.price_currency""")
                .param("plan", plan.name())
                .param("amount", price.amount())
                .param("currency", price.currency().getCurrencyCode())
                .update();
    }
}
