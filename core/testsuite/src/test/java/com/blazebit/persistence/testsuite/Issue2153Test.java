/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright Blazebit
 */

package com.blazebit.persistence.testsuite;

import com.blazebit.persistence.CriteriaBuilder;
import com.blazebit.persistence.FinalSetOperationSubqueryBuilder;
import com.blazebit.persistence.SubqueryBuilder;
import com.blazebit.persistence.testsuite.base.jpa.category.NoDatanucleus;
import com.blazebit.persistence.testsuite.base.jpa.category.NoEclipselink;
import com.blazebit.persistence.testsuite.base.jpa.category.NoOpenJPA;
import com.blazebit.persistence.testsuite.entity.Document;
import com.blazebit.persistence.testsuite.entity.Person;
import org.junit.Before;
import org.junit.Test;
import org.junit.experimental.categories.Category;

import static org.junit.Assert.assertEquals;

@Category({ NoDatanucleus.class, NoEclipselink.class, NoOpenJPA.class })
public class Issue2153Test extends AbstractCoreTest {

    private Document document;
    private SubqueryBuilder<CriteriaBuilder<Document>> subquery;

    @Override
    public void setUpOnce() {
        cleanDatabase();
    }

    @Before
    public void setUp() {
        Person owner = new Person("P1");
        em.persist(owner);
        document = new Document("D1", owner);
        em.persist(document);
        em.flush();

        subquery = cbf.create(em, Document.class, "d").where("d.id").in()
                .from(Document.class, "d1").select("d1.id").where("d1.name").eq("none");
    }

    @Test
    public void testEndOriginalAfterEndSet() {
        FinalSetOperationSubqueryBuilder<CriteriaBuilder<Document>> set = subquery.unionAll()
                .from(Document.class, "d2").select("d2.id").endSet();

        verifyException(subquery, IllegalStateException.class, s -> s.end());
        assertUnion(set.end());
    }

    @Test
    public void testEndOriginalAfterNestedSet() {
        FinalSetOperationSubqueryBuilder<CriteriaBuilder<Document>> set = subquery.startUnionAll()
                .from(Document.class, "d2").select("d2.id").endSet().endSet();

        verifyException(subquery, IllegalStateException.class, s -> s.end());
        assertUnion(set.end());
    }

    private void assertUnion(CriteriaBuilder<Document> cb) {
        assertEquals("SELECT d FROM Document d WHERE d.id IN (SELECT d1.id FROM Document d1 WHERE d1.name = :param_0\n"
                + "UNION ALL\nSELECT d2.id FROM Document d2)", cb.getQueryString());
        assertEquals(document, cb.getSingleResult());
    }
}
