package com.learningplatform.learning.infrastructure;

import com.learningplatform.learning.application.port.AccessLog;
import com.learningplatform.learning.domain.AccessRecord;
import com.learningplatform.sharedkernel.UserId;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public final class InMemoryAccessLog implements AccessLog {

    private final List<AccessRecord> records = new CopyOnWriteArrayList<>();

    @Override
    public void append(AccessRecord record) {
        records.add(record);
    }

    @Override
    public List<AccessRecord> findByStudent(UserId student) {
        return records.stream().filter(record -> record.student().equals(student)).toList();
    }

    @Override
    public List<AccessRecord> findBetween(Instant from, Instant to) {
        return records.stream().filter(record -> !record.at().isBefore(from) && record.at().isBefore(to)).toList();
    }

    @Override
    public void forget(UserId user) {
        records.removeIf(record -> record.student().equals(user));
    }
}
