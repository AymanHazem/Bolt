package com.bolt.repository;

import com.bolt.model.UrlDocument;
import com.mongodb.MongoClientSettings;
import com.mongodb.client.result.UpdateResult;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UrlRepositoryCustomImplTest {

    @Mock
    private MongoTemplate mongoTemplate;

    private UrlRepositoryCustomImpl repository;

    @BeforeEach
    void setUp() {
        repository = new UrlRepositoryCustomImpl(mongoTemplate);
    }

    @Test
    void deactivateActiveRequiresNonBlankOwnerAndMatchesOwnerInQuery() {
        assertThat(repository.deactivateActive("abc", null, Instant.now())).isFalse();
        assertThat(repository.deactivateActive("abc", "  ", Instant.now())).isFalse();
        verifyNoInteractions(mongoTemplate);

        ArgumentCaptor<Query> queryCaptor = ArgumentCaptor.forClass(Query.class);
        when(mongoTemplate.updateFirst(queryCaptor.capture(), any(Update.class), eq(UrlDocument.class)))
                .thenReturn(UpdateResult.acknowledged(1, 1L, null));

        boolean updated = repository.deactivateActive("abc", "owner-1", Instant.parse("2026-12-03T00:00:00Z"));

        assertThat(updated).isTrue();
        Document queryObj = queryCaptor.getValue().getQueryObject();
        String json = queryObj.toJson(MongoClientSettings.getDefaultCodecRegistry().get(Document.class));
        assertThat(json).contains("\"ownerId\": \"owner-1\"").contains("\"alias\": \"abc\"");
    }

    @Test
    void findOwnedCombinesExpiryAndQuotedSearchRegexAndSkipsCountOnPartialFirstPage() {
        Pageable pageable = PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "createdAt"));
        UrlDocument doc = UrlDocument.builder().alias("a+b").originalUrl("https://example.com").ownerId("owner-1").build();

        ArgumentCaptor<Query> queryCaptor = ArgumentCaptor.forClass(Query.class);
        when(mongoTemplate.find(queryCaptor.capture(), eq(UrlDocument.class))).thenReturn(List.of(doc));

        Page<UrlDocument> page = repository.findOwned("owner-1", "a+b?(x)", Instant.parse("2026-12-03T00:00:00Z"), pageable);

        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent()).containsExactly(doc);
        verify(mongoTemplate, never()).count(any(Query.class), eq(UrlDocument.class));

        Document queryObj = queryCaptor.getValue().getQueryObject();
        String json = queryObj.toJson(MongoClientSettings.getDefaultCodecRegistry().get(Document.class));
        assertThat(json).contains("\\\\Qa+b?(x)\\\\E");
    }
}
