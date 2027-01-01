/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright Blazebit
 */

package com.blazebit.persistence.view.testsuite.limit;

import com.blazebit.persistence.CriteriaBuilder;
import com.blazebit.persistence.testsuite.base.jpa.category.NoDatanucleus;
import com.blazebit.persistence.testsuite.base.jpa.category.NoEclipselink;
import com.blazebit.persistence.testsuite.base.jpa.category.NoOpenJPA;
import com.blazebit.persistence.testsuite.entity.Document;
import com.blazebit.persistence.testsuite.entity.Person;
import com.blazebit.persistence.testsuite.tx.TxVoidWork;
import com.blazebit.persistence.view.CorrelationBuilder;
import com.blazebit.persistence.view.CorrelationProvider;
import com.blazebit.persistence.view.EntityView;
import com.blazebit.persistence.view.EntityViewSetting;
import com.blazebit.persistence.view.FetchStrategy;
import com.blazebit.persistence.view.Limit;
import com.blazebit.persistence.view.MappingCorrelated;
import com.blazebit.persistence.view.testsuite.AbstractEntityViewTest;
import com.blazebit.persistence.view.testsuite.limit.model.DocumentLimitView;
import com.blazebit.persistence.view.testsuite.limit.model.PersonLimitView;
import org.junit.Test;
import org.junit.experimental.categories.Category;

import javax.persistence.EntityManager;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

@Category({ NoEclipselink.class, NoDatanucleus.class, NoOpenJPA.class })
public class Issue2157Test extends AbstractEntityViewTest {

    @Override
    public void setUpOnce() {
        cleanDatabase();
        transactional(new TxVoidWork() {
            @Override
            public void work(EntityManager em) {
                Person owner = new Person("a");
                em.persist(owner);
                em.persist(new Person("b"));
                for (int age = 3; age > 0; age--) {
                    Document doc = new Document("doc" + age, owner);
                    doc.setAge(age);
                    em.persist(doc);
                }
            }
        });
    }

    @Test
    public void testLimitOne() {
        List<DocumentLimitView> docs = fetch(FirstDocument.class);
        assertEquals(1, docs.size());
        assertEquals("doc1", docs.get(0).getName());
    }

    @Test
    public void testLimitTwo() {
        List<DocumentLimitView> docs = fetch(FirstTwoDocuments.class);
        assertEquals(2, docs.size());
        assertUnorderedEquals(Arrays.asList(docs.get(0).getName(), docs.get(1).getName()), Arrays.asList("doc1", "doc2"));
    }

    private <T extends PersonLimitView> List<DocumentLimitView> fetch(Class<T> type) {
        CriteriaBuilder<T> cb = build(DocumentLimitView.class, type).applySetting(EntityViewSetting.create(type),
                cbf.create(em, Person.class, "p").orderByAsc("p.name"));
        String view = type.getSimpleName();
        assertEquals("SELECT p.id AS " + view + "_id, p.name AS " + view + "_name, p.id AS " + view
                + "_ownedDocuments FROM Person p ORDER BY p.name ASC", cb.getQueryString());
        List<T> people = cb.getResultList();
        assertEquals(2, people.size());
        assertTrue(people.get(1).getOwnedDocuments().isEmpty());
        return people.get(0).getOwnedDocuments();
    }

    @EntityView(Person.class)
    public interface FirstDocument extends PersonLimitView {
        @Limit(limit = "1", order = {"age", "id"})
        @MappingCorrelated(correlationBasis = "this", correlator = ByOwner.class, fetch = FetchStrategy.SELECT)
        List<DocumentLimitView> getOwnedDocuments();
    }

    @EntityView(Person.class)
    public interface FirstTwoDocuments extends PersonLimitView {
        @Limit(limit = "2", order = {"age", "id"})
        @MappingCorrelated(correlationBasis = "this", correlator = ByOwner.class, fetch = FetchStrategy.SELECT)
        List<DocumentLimitView> getOwnedDocuments();
    }

    public static class ByOwner implements CorrelationProvider {
        @Override
        public void applyCorrelation(CorrelationBuilder builder, String expression) {
            builder.correlate(emf.getMetamodel().entity(Document.class))
                    .on(builder.getCorrelationAlias() + ".owner").eqExpression(expression)
                    .end();
        }
    }
}
