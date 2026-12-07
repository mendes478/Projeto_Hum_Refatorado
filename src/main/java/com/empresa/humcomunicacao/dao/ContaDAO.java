package com.empresa.humcomunicacao.dao;

import java.util.List;

import com.empresa.humcomunicacao.model.Conta;
import com.empresa.humcomunicacao.model.Notificacao;

public class ContaDAO extends Dao {

    public static Conta buscar(Long id) {
        return buscar(Conta.class, id);
    }

    public static Conta buscarPorEmail(String email) {
        if (email == null || email.isBlank()) {
            return null;
        }
        return ler(em -> em.createQuery("from Conta c where lower(c.email) = :email", Conta.class)
                .setParameter("email", email.trim().toLowerCase()).getResultStream().findFirst().orElse(null));
    }

    public static Conta buscarPorHashRecuperacao(String hash) {
        return ler(em -> em.createQuery("from Conta c where c.hashRecuperacao = :h", Conta.class)
                .setParameter("h", hash).getResultStream().findFirst().orElse(null));
    }

    public static List<Conta> listar() {
        return ler(em -> em.createQuery("from Conta c order by c.nome", Conta.class).getResultList());
    }

    public static List<Notificacao> notificacoes(int limite) {
        return ler(em -> em.createQuery("from Notificacao n order by n.data desc, n.id desc", Notificacao.class)
                .setMaxResults(limite).getResultList());
    }

    public static long notificacoesNaoLidas() {
        return contar("select count(n) from Notificacao n where n.lida is null or n.lida = false");
    }

    public static void marcarNotificacoesLidas() {
        gravar(em -> em.createQuery("update Notificacao n set n.lida = true where n.lida is null or n.lida = false")
                .executeUpdate());
    }
}
