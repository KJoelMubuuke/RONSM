package com.learningplatform.content.infrastructure;

import com.learningplatform.content.application.port.ReviewPolicy;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.Objects;

/** The review setting in content.setting; no row means the default, review required. */
public final class JdbcReviewPolicy implements ReviewPolicy {

    private static final String NAME = "premium_guide_review_required";

    private final JdbcClient jdbc;

    public JdbcReviewPolicy(JdbcClient jdbc) {
        this.jdbc = Objects.requireNonNull(jdbc);
    }

    @Override
    public boolean premiumGuideReviewRequired() {
        return jdbc.sql("select enabled from content.setting where name = :name").param("name", NAME)
                .query(Boolean.class).optional().orElse(true);
    }

    @Override
    public void requirePremiumGuideReview(boolean required) {
        jdbc.sql("""
                insert into content.setting (name, enabled) values (:name, :enabled)
                on conflict (name) do update set enabled = excluded.enabled""")
                .param("name", NAME).param("enabled", required).update();
    }
}
