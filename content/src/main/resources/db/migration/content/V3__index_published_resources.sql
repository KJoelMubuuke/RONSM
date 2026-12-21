-- The catalogue is read far more often than it is written, always the published resources, newest first,
-- a page at a time (NFR-002, A-48). With these indexes a page is read without looking at every resource.
create index resource_published_by_type on content.resource (type, published_at desc nulls last, id)
    where status = 'PUBLISHED';
create index resource_published on content.resource (published_at desc nulls last, id)
    where status = 'PUBLISHED';
-- FR-039: the guides that solve a paper.
create index resource_question_paper on content.resource (question_paper_id)
    where question_paper_id is not null;
