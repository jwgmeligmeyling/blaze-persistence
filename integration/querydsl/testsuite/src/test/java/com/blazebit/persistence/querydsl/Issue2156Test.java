/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright Blazebit
 */

package com.blazebit.persistence.querydsl;

import com.blazebit.persistence.testsuite.AbstractCoreTest;
import com.blazebit.persistence.testsuite.base.jpa.category.NoDatanucleus;
import com.blazebit.persistence.testsuite.base.jpa.category.NoEclipselink;
import com.blazebit.persistence.testsuite.base.jpa.category.NoFirebird;
import com.blazebit.persistence.testsuite.base.jpa.category.NoMSSQL;
import com.blazebit.persistence.testsuite.base.jpa.category.NoMySQLOld;
import com.blazebit.persistence.testsuite.base.jpa.category.NoOpenJPA;
import com.blazebit.persistence.testsuite.base.jpa.category.NoOracle;
import com.blazebit.persistence.testsuite.entity.Document;
import com.blazebit.persistence.testsuite.entity.Person;
import com.blazebit.persistence.testsuite.entity.QDocument;
import com.blazebit.persistence.testsuite.tx.TxVoidWork;
import com.querydsl.core.types.Expression;
import org.junit.Test;
import org.junit.experimental.categories.Category;

import javax.persistence.EntityManager;
import java.util.Collections;

import static com.blazebit.persistence.querydsl.JPQLNextExpressions.select;
import static com.blazebit.persistence.querydsl.SetUtils.except;
import static com.blazebit.persistence.querydsl.SetUtils.intersect;
import static com.blazebit.persistence.querydsl.SetUtils.union;
import static com.blazebit.persistence.querydsl.SetUtils.unionAll;
import static org.junit.Assert.assertEquals;

@Category({ NoMySQLOld.class, NoFirebird.class, NoDatanucleus.class, NoEclipselink.class, NoOpenJPA.class })
public class Issue2156Test extends AbstractCoreTest {

    @Override
    public void setUpOnce() {
        cleanDatabase();
        transactional(new TxVoidWork() {
            @Override
            public void work(EntityManager em) {
                Person owner = new Person("pers");
                em.persist(owner);
                em.persist(new Document("doc", owner));
            }
        });
    }

    @Test
    public void testUnionWithNestedExcept() {
        assertNested(union(ids("a"), except(ids("b"), ids("c"))), "UNION", "");
    }

    @Test
    public void testExceptWithNestedExcept() {
        assertNested(except(ids("a"), except(ids("b"), ids("c"), ids("e"))), "EXCEPT",
                "\nEXCEPT\nSELECT e.id FROM Document e");
    }

    @Test
    @Category(NoMSSQL.class)
    public void testIntersectWithNestedExceptAndLimit() {
        QDocument b = new QDocument("b");
        QDocument c = new QDocument("c");
        QDocument d = new QDocument("d");
        Expression<Long> set = intersect(ids("a"), except(
                select(b.id).from(b).orderBy(b.id.asc()).limit(1),
                select(c.id).from(c).where(c.name.eq("other"))));
        BlazeJPAQuery<String> query = new BlazeJPAQuery<String>(em, cbf).from(d).select(d.name).where(d.id.in(set));
        assertEquals("SELECT d.name FROM Document d WHERE d.id IN (SELECT a.id FROM Document a\n"
                + "INTERSECT\n(SELECT b.id FROM Document b ORDER BY b.id ASC LIMIT 1\n"
                + "EXCEPT\nSELECT c.id FROM Document c WHERE c.name = :param_0))", query.getQueryString());
        assertEquals(Collections.singletonList("doc"), query.fetch());
    }

    @Test
    @Category({ NoMSSQL.class, NoOracle.class })
    public void testUnionAllWithNestedUnionAndOrderBy() {
        QDocument b = new QDocument("b");
        QDocument d = new QDocument("d");
        Expression<Long> set = unionAll(ids("a"), union(select(b.id).from(b).orderBy(b.id.asc()), ids("c")));
        BlazeJPAQuery<String> query = new BlazeJPAQuery<String>(em, cbf).from(d).select(d.name).where(d.id.in(set));
        assertEquals("SELECT d.name FROM Document d WHERE d.id IN (SELECT a.id FROM Document a\n"
                + "UNION ALL\n(SELECT b.id FROM Document b ORDER BY b.id ASC\n"
                + "UNION\nSELECT c.id FROM Document c))", query.getQueryString());
        assertEquals(Collections.singletonList("doc"), query.fetch());
    }

    private Expression<Long> ids(String alias) {
        QDocument doc = new QDocument(alias);
        return select(doc.id).from(doc);
    }

    private void assertNested(Expression<Long> set, String operator, String tail) {
        QDocument d = new QDocument("d");
        BlazeJPAQuery<String> query = new BlazeJPAQuery<String>(em, cbf).from(d).select(d.name).where(d.id.in(set));
        assertEquals("SELECT d.name FROM Document d WHERE d.id IN (SELECT a.id FROM Document a\n"
                + operator + "\n(SELECT b.id FROM Document b\nEXCEPT\nSELECT c.id FROM Document c" + tail + "))",
                query.getQueryString());
        assertEquals(Collections.singletonList("doc"), query.fetch());
    }
}
