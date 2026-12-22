package com.learningplatform.learning.application.port;

import com.learningplatform.learning.domain.Bookmark;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.UserId;

import java.util.List;
import java.util.Optional;

public interface BookmarkRepository {

    void save(Bookmark bookmark);

    void delete(UserId student, ResourceRef resource);

    Optional<Bookmark> find(UserId student, ResourceRef resource);

    List<Bookmark> findByStudent(UserId student);

    /** A-50: removes the student's saved items when their account is erased. */
    void forget(UserId user);
}
