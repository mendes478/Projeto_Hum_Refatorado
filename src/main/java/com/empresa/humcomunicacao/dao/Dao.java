package com.empresa.humcomunicacao.dao;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

import com.empresa.humcomunicacao.util.Config;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.Persistence;

public class Dao {

    private static EntityManagerFactory fabrica;

    public static synchronized EntityManagerFactory fabrica() {
        if (fabrica == null || !fabrica.isOpen()) {
            Map<String, Object> p = new HashMap<>();
            p.put("hibernate.connection.url", Config.ler("HUM_DB_URL", "jdbc:db2://bancodedados:50000/MAVENDB"));
            p.put("hibernate.connection.username", Config.ler("HUM_DB_USUARIO", "db2admin"));
            p.put("hibernate.connection.password", Config.ler("HUM_DB_SENHA", "senha123"));
            Config.ler("HUM_DB_DRIVER").ifPresent(v -> p.put("hibernate.connection.driver_class", v));
            Config.ler("HUM_DB_DIALETO").ifPresent(v -> p.put("hibernate.dialect", v));
            p.put("hibernate.hbm2ddl.auto", Config.ler("HUM_DB_DDL", "update"));
            p.put("hibernate.show_sql", String.valueOf(Config.lerBooleano("HUM_DB_MOSTRAR_SQL", false)));
            fabrica = Persistence.createEntityManagerFactory("com.empresa.humcomunicacao.jpa", p);
        }
        return fabrica;
    }

    public static synchronized void fechar() {
        if (fabrica != null && fabrica.isOpen()) {
            fabrica.close();
        }
        fabrica = null;
    }

    public static <R> R ler(Function<EntityManager, R> consulta) {
        try (EntityManager em = fabrica().createEntityManager()) {
            return consulta.apply(em);
        }
    }

    public static <R> R gravar(Function<EntityManager, R> operacao) {
        EntityManager em = fabrica().createEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            R resultado = operacao.apply(em);
            tx.commit();
            return resultado;
        } catch (RuntimeException e) {
            if (tx.isActive()) {
                tx.rollback();
            }
            throw e;
        } finally {
            em.close();
        }
    }

    public static <T> T salvar(T entidade) {
        return gravar(em -> em.merge(entidade));
    }

    public static <T> T buscar(Class<T> tipo, Object id) {
        return id == null ? null : ler(em -> em.find(tipo, id));
    }

    public static void remover(Class<?> tipo, Object id) {
        gravar(em -> {
            Object entidade = em.find(tipo, id);
            if (entidade != null) {
                em.remove(entidade);
            }
            return null;
        });
    }

    public static long contar(String jpql) {
        return ler(em -> em.createQuery(jpql, Long.class).getSingleResult());
    }
}
