package com.empresa.humcomunicacao.dao;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.hibernate.Hibernate;

import com.empresa.humcomunicacao.model.Campanha;
import com.empresa.humcomunicacao.model.Contato;
import com.empresa.humcomunicacao.model.Segmento;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;

public class ContatoDAO extends Dao {

    private static final int BLOCO = 500;

    public static List<Contato> buscar(String texto, Long idSegmento, Boolean descadastrados, int pagina, int tamanho) {
        return ler(em -> {
            String jpql = "select distinct c from Contato c left join fetch c.segmentos left join c.emails email where 1=1 "
                    + filtros(texto, idSegmento, descadastrados) + " order by c.nome";
            var query = em.createQuery(jpql, Contato.class);
            parametros(query, texto, idSegmento);
            query.setFirstResult(pagina * tamanho);
            query.setMaxResults(tamanho);
            List<Contato> contatos = query.getResultList();
            contatos.forEach(c -> Hibernate.initialize(c.getEmails()));
            return contatos;
        });
    }

    public static long contar(String texto, Long idSegmento, Boolean descadastrados) {
        return ler(em -> {
            String jpql = "select count(distinct c) from Contato c left join c.emails email where 1=1 "
                    + filtros(texto, idSegmento, descadastrados);
            var query = em.createQuery(jpql, Long.class);
            parametros(query, texto, idSegmento);
            return query.getSingleResult();
        });
    }

    private static String filtros(String texto, Long idSegmento, Boolean descadastrados) {
        String f = "";
        if (texto != null && !texto.isBlank()) {
            f += " and (lower(c.nome) like :texto or c.telefone like :texto or c.id like :texto or lower(email) like :texto)";
        }
        if (idSegmento != null) {
            f += " and exists (select s.id from Contato c2 join c2.segmentos s where c2.id = c.id and s.id = :segmento)";
        }
        if (Boolean.TRUE.equals(descadastrados)) {
            f += " and c.optOut = true";
        } else if (Boolean.FALSE.equals(descadastrados)) {
            f += " and (c.optOut is null or c.optOut = false)";
        }
        return f;
    }

    private static void parametros(Query query, String texto, Long idSegmento) {
        if (texto != null && !texto.isBlank()) {
            query.setParameter("texto", "%" + texto.trim().toLowerCase() + "%");
        }
        if (idSegmento != null) {
            query.setParameter("segmento", idSegmento);
        }
    }

    public static Contato buscarPorCpf(String cpf) {
        if (cpf == null || cpf.isBlank()) {
            return null;
        }
        return ler(em -> {
            List<Contato> lista = em.createQuery(
                    "select distinct c from Contato c left join fetch c.segmentos where c.id = :cpf", Contato.class)
                    .setParameter("cpf", cpf.trim()).getResultList();
            if (lista.isEmpty()) {
                return null;
            }
            Hibernate.initialize(lista.get(0).getEmails());
            Hibernate.initialize(lista.get(0).getEmailsAtivos());
            return lista.get(0);
        });
    }

    public static Contato buscarPorToken(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        return ler(em -> em.createQuery("select c from Contato c where c.tokenDescadastro = :t", Contato.class)
                .setParameter("t", token.trim()).getResultStream().findFirst().orElse(null));
    }

    public static List<Contato> destinatarios(Campanha campanha) {
        return ler(em -> {
            String base = "select distinct c from Contato c left join fetch c.emails left join fetch c.emailsAtivos "
                    + "where (c.optOut is null or c.optOut = false) ";
            if (campanha.isEnvioRapido()) {
                List<Contato> todos = new ArrayList<>();
                for (List<String> bloco : blocos(new ArrayList<>(campanha.getCpfsSelecionados()))) {
                    todos.addAll(em.createQuery(base + "and c.id in (:cpfs)", Contato.class)
                            .setParameter("cpfs", bloco).getResultList());
                }
                return todos;
            }
            if (campanha.isTodosSegmentos()) {
                return em.createQuery(base + "order by c.nome", Contato.class).getResultList();
            }
            Set<Long> ids = campanha.getSegmentos().stream().map(Segmento::getId).collect(Collectors.toSet());
            if (ids.isEmpty()) {
                return new ArrayList<Contato>();
            }
            return em.createQuery(base + "and exists (select 1 from Contato c2 join c2.segmentos s "
                    + "where c2 = c and s.id in (:ids)) order by c.nome", Contato.class)
                    .setParameter("ids", ids).getResultList();
        });
    }

    public static void remover(List<Contato> contatos) {
        List<String> cpfs = contatos.stream().map(Contato::getCPF).collect(Collectors.toList());
        gravar(em -> {
            for (List<String> bloco : blocos(cpfs)) {
                em.createQuery("update Envio e set e.cpf = null, e.destino = null, "
                        + "e.nomeDestinatario = '(contato removido)' where e.cpf in (:cpfs)")
                        .setParameter("cpfs", bloco).executeUpdate();
            }
            for (String cpf : cpfs) {
                Contato c = em.find(Contato.class, cpf);
                if (c != null) {
                    em.remove(c);
                }
            }
            return null;
        });
    }

    public static List<String> cpfsDescadastrados(EntityManager em) {
        return em.createQuery("select c.id from Contato c where c.optOut = true", String.class).getResultList();
    }

    public static void removerTodos(EntityManager em) {
        em.createNativeQuery("DELETE FROM TB_CONTATO_SEGMENTO").executeUpdate();
        em.createNativeQuery("DELETE FROM TB_CONTATO_EMAIL").executeUpdate();
        em.createNativeQuery("DELETE FROM TB_CONTATO_EMAIL_ATIVO").executeUpdate();
        em.createQuery("DELETE FROM Contato").executeUpdate();
    }

    public static void garantirTokens(List<Contato> contatos) {
        List<Contato> semToken = contatos.stream().filter(c -> c.getTokenDescadastro() == null).collect(Collectors.toList());
        if (semToken.isEmpty()) {
            return;
        }
        gravar(em -> {
            for (Contato c : semToken) {
                c.setTokenDescadastro(java.util.UUID.randomUUID().toString());
                em.createQuery("update Contato c set c.tokenDescadastro = :t where c.id = :id")
                        .setParameter("t", c.getTokenDescadastro()).setParameter("id", c.getCPF()).executeUpdate();
            }
            return null;
        });
    }

    private static <X> List<List<X>> blocos(List<X> lista) {
        List<List<X>> resultado = new ArrayList<>();
        for (int i = 0; i < lista.size(); i += BLOCO) {
            resultado.add(lista.subList(i, Math.min(lista.size(), i + BLOCO)));
        }
        return resultado;
    }

    public static List<Segmento> segmentos() {
        return ler(em -> em.createQuery("from Segmento order by nome", Segmento.class).getResultList());
    }

    public static Segmento segmentoPorNome(String nome) {
        if (nome == null || nome.isBlank()) {
            return null;
        }
        return ler(em -> em.createQuery("from Segmento s where lower(s.nome) = :nome", Segmento.class)
                .setParameter("nome", nome.trim().toLowerCase()).getResultStream().findFirst().orElse(null));
    }

    public static long contatosNoSegmento(Long idSegmento) {
        return ler(em -> em.createQuery(
                "select count(distinct c) from Contato c join c.segmentos s where s.id = :id", Long.class)
                .setParameter("id", idSegmento).getSingleResult());
    }

    public static void removerSegmento(Long id) {
        gravar(em -> {
            em.createNativeQuery("DELETE FROM TB_CONTATO_SEGMENTO WHERE ID_SEGMENTO = ?1").setParameter(1, id).executeUpdate();
            em.createNativeQuery("DELETE FROM TB_CAMPANHA_SEGMENTO WHERE ID_SEGMENTO = ?1").setParameter(1, id).executeUpdate();
            Segmento s = em.find(Segmento.class, id);
            if (s != null) {
                em.remove(s);
            }
            return null;
        });
    }
}
