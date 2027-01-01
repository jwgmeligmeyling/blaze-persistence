/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright Blazebit
 */

package com.blazebit.persistence.testsuite;

import com.blazebit.persistence.CriteriaBuilder;
import com.blazebit.persistence.testsuite.base.jpa.category.NoMySQLOld;
import com.blazebit.persistence.testsuite.entity.Person;
import com.blazebit.persistence.testsuite.tx.TxVoidWork;
import org.junit.Test;
import org.junit.experimental.categories.Category;

import javax.persistence.EntityManager;
import javax.persistence.Tuple;
import java.util.List;

import static org.junit.Assert.assertEquals;

@Category({ NoMySQLOld.class })
public class Issue2154Test extends AbstractCoreTest {

    @Override
    public void setUpOnce() {
        cleanDatabase();
        transactional(new TxVoidWork() {
            @Override
            public void work(EntityManager em) {
                for (long age = 1; age <= 3; age++) {
                    Person person = new Person("pers");
                    person.setAge(age);
                    em.persist(person);
                }
            }
        });
    }

    @Test
    public void testNamedWindowFilter() {
        CriteriaBuilder<Tuple> cb = cbf.create(em, Tuple.class).from(Person.class, "p");
        cb.window("x").filter().where("p.age").gt(1L).end();
        cb.select("SUM(p.age) OVER (x)");
        String query = cb.getQueryString();
        assertEquals(5L, ((Number) cb.getResultList().get(0).get(0)).longValue());
        assertEquals(cbf.create(em, Tuple.class).from(Person.class, "p").window("x").end()
                .select("SUM(p.age) FILTER (WHERE p.age > :param_0) OVER (x)").getQueryString(), query);
    }

    @Test
    public void testSharedWindowWithFunctionFilter() {
        CriteriaBuilder<Tuple> cb = cbf.create(em, Tuple.class).from(Person.class, "p");
        cb.window("x").partitionBy("p.name").filter().where("age").gt(1L).end();
        cb.select("SUM(p.age) FILTER (WHERE p.age < 3) OVER x")
                .select("SUM(p.age) OVER (x)");
        String query = cb.getQueryString();
        List<Tuple> rows = cb.getResultList();
        assertEquals(3, rows.size());
        for (Tuple row : rows) {
            assertEquals(2L, ((Number) row.get(0)).longValue());
            assertEquals(5L, ((Number) row.get(1)).longValue());
        }
        assertEquals(cbf.create(em, Tuple.class).from(Person.class, "p").window("x").partitionBy("p.name").end()
                .select("SUM(p.age) FILTER (WHERE p.age > :param_0 AND p.age < 3) OVER x")
                .select("SUM(p.age) FILTER (WHERE p.age > :param_0) OVER (x)").getQueryString(), query);
    }
}
