/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright Blazebit
 */

package com.blazebit.persistence.testsuite;

import static org.junit.Assert.assertEquals;

import javax.persistence.EntityManager;

import com.blazebit.persistence.CriteriaBuilder;
import com.blazebit.persistence.testsuite.entity.Document;
import com.blazebit.persistence.testsuite.entity.Person;
import com.blazebit.persistence.testsuite.tx.TxVoidWork;
import org.junit.Test;

public class Issue2152Test extends AbstractCoreTest {

    @Override
    public void setUpOnce() {
        cleanDatabase();
        transactional(new TxVoidWork() {
            @Override
            public void work(EntityManager em) {
                Person p1 = new Person("P1");
                Person p2 = new Person("P2");
                em.persist(p1);
                em.persist(p2);
                em.persist(new Document("D1", p1));
                em.persist(new Document("D2", p2));
            }
        });
    }

    @Test
    public void copyWithExplicitSelect() {
        CriteriaBuilder<Document> copy = cbf.create(em, Document.class, "d")
                .copy(Document.class).select("d");

        assertEquals("SELECT d FROM Document d", copy.getQueryString());
        assertEquals(2, copy.getResultList().size());
    }

    @Test
    public void copyWithDefaultSelect() {
        CriteriaBuilder<Document> copy = cbf.create(em, Document.class, "d")
                .copy(Document.class);

        assertEquals("SELECT d FROM Document d", copy.getQueryString());
        assertEquals(2, copy.getResultList().size());
    }

    @Test
    public void copyWithDifferentEntityType() {
        CriteriaBuilder<Person> copy = cbf.create(em, Document.class, "d")
                .copy(Person.class).select("d.owner");

        assertEquals("SELECT owner_1 FROM Document d JOIN d.owner owner_1", copy.getQueryString());
        assertEquals(2, copy.getResultList().size());
    }
}
