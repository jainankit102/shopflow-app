package com.shopflow.payment;

import org.bson.Document;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;

/**
 * Creates indexes at startup (idempotent: creating an existing index is a no-op).
 * In production, index creation is usually a reviewed migration (e.g. Mongock), because building an
 * index on a huge collection can be expensive.
 */

@Component
public class MongoIndexes implements ApplicationRunner {
    
    private final MongoTemplate mongoTemplate;

    public MongoIndexes(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
       var payments = mongoTemplate.getCollection("payments");
       payments.createIndex(Indexes.ascending("orderId"), new IndexOptions().unique(true).name("ux_order"));

       payments.createIndex(new Document("eventPublished", 1).append("createdAt", 1), new IndexOptions().name("ix_unpublished"));
    }
}
