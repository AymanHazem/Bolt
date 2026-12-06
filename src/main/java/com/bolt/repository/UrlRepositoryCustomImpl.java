package com.bolt.repository;

import com.bolt.model.UrlDocument;
import com.mongodb.client.result.UpdateResult;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

@RequiredArgsConstructor
public class UrlRepositoryCustomImpl implements UrlRepositoryCustom {

    private final MongoTemplate mongoTemplate;

    @Override
    public boolean deactivateActive(String alias, String ownerId, Instant now) {
        if (!StringUtils.hasText(ownerId)) {
            return false;
        }
        Query query = new Query(new Criteria().andOperator(
                Criteria.where("alias").is(alias),
                Criteria.where("ownerId").is(ownerId),
                Criteria.where("active").is(true),
                new Criteria().orOperator(
                        Criteria.where("expiresAt").is(null),
                        Criteria.where("expiresAt").gt(now)
                )
        ));
        UpdateResult result = mongoTemplate.updateFirst(query, Update.update("active", false), UrlDocument.class);
        return result.getModifiedCount() > 0;
    }

    @Override
    public boolean deactivateExpired(String alias, Instant now) {
        Query query = new Query(
                Criteria.where("alias").is(alias)
                        .and("active").is(true)
                        .and("expiresAt").ne(null).lte(now)
        );
        UpdateResult result = mongoTemplate.updateFirst(query, Update.update("active", false), UrlDocument.class);
        return result.getModifiedCount() > 0;
    }

    @Override
    public Page<UrlDocument> findOwned(String ownerId, String q, Instant now, Pageable pageable) {
        if (!StringUtils.hasText(ownerId)) {
            return Page.empty(pageable);
        }
        List<Criteria> filters = new ArrayList<>(4);
        filters.add(Criteria.where("ownerId").is(ownerId));
        filters.add(Criteria.where("active").is(true));
        filters.add(new Criteria().orOperator(
                Criteria.where("expiresAt").is(null),
                Criteria.where("expiresAt").gt(now)
        ));
        if (StringUtils.hasText(q)) {
            // shortcut: per-owner regex scan without full-text index, upgrade if single user exceeds ~10k links
            Pattern pattern = Pattern.compile(Pattern.quote(q.trim()), Pattern.CASE_INSENSITIVE);
            filters.add(new Criteria().orOperator(
                    Criteria.where("alias").regex(pattern),
                    Criteria.where("originalUrl").regex(pattern)
            ));
        }
        Query query = new Query(new Criteria().andOperator(filters)).with(pageable);
        List<UrlDocument> docs = mongoTemplate.find(query, UrlDocument.class);
        return PageableExecutionUtils.getPage(
                docs,
                pageable,
                () -> mongoTemplate.count(Query.of(query).limit(-1).skip(-1), UrlDocument.class)
        );
    }
}
