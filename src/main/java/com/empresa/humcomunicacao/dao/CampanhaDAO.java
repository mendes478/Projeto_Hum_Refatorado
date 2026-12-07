package com.empresa.humcomunicacao.dao;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.empresa.humcomunicacao.model.Campanha;
import com.empresa.humcomunicacao.model.Envio;
import com.empresa.humcomunicacao.model.EventoEnvio;

public class CampanhaDAO extends Dao {

    public static Campanha buscar(Long id) {
        return buscar(Campanha.class, id);
    }

    public static List<Campanha> listar(String texto, Campanha.Status status) {
        return ler(em -> {
            String jpql = "select c from Campanha c where 1=1 ";
            if (texto != null && !texto.isBlank()) {
                jpql += "and (lower(c.titulo) like :texto or lower(c.assunto) like :texto) ";
            }
            if (status != null) {
                jpql += "and c.status = :status ";
            }
            var query = em.createQuery(jpql + "order by c.dataCriacao desc, c.id desc", Campanha.class);
            if (texto != null && !texto.isBlank()) {
                query.setParameter("texto", "%" + texto.trim().toLowerCase() + "%");
            }
            if (status != null) {
                query.setParameter("status", status);
            }
            return query.getResultList();
        });
    }

    public static List<Campanha> comSegmento(Long idSegmento) {
        // sem distinct: o DB2 não compara a coluna CLOB do conteúdo
        return ler(em -> em.createQuery("select c from Campanha c where exists (select 1 from Campanha c2 join c2.segmentos s "
                + "where c2.id = c.id and s.id = :id) order by c.dataCriacao desc, c.id desc", Campanha.class)
                .setParameter("id", idSegmento)
                .getResultList());
    }

    public static List<Campanha> agendadasVencidas() {
        return ler(em -> em.createQuery("select c from Campanha c where c.status = :status "
                + "and (c.dataAgendamento is null or c.dataAgendamento <= :agora) order by c.dataAgendamento", Campanha.class)
                .setParameter("status", Campanha.Status.AGENDADA)
                .setParameter("agora", LocalDateTime.now())
                .getResultList());
    }

    public static boolean reservarParaEnvio(Long id) {
        int alteradas = gravar(em -> em.createQuery(
                "update Campanha c set c.status = :enviando where c.id = :id and c.status = :agendada")
                .setParameter("enviando", Campanha.Status.ENVIANDO)
                .setParameter("agendada", Campanha.Status.AGENDADA)
                .setParameter("id", id)
                .executeUpdate());
        return alteradas == 1;
    }

    public static List<Campanha> enviadasEntre(LocalDateTime de, LocalDateTime ate) {
        return ler(em -> em.createQuery("select c from Campanha c where c.dataEnvio is not null "
                + "and c.dataEnvio >= :de and c.dataEnvio <= :ate order by c.dataEnvio desc", Campanha.class)
                .setParameter("de", de).setParameter("ate", ate).getResultList());
    }

    public static List<Campanha> ultimasEnviadas(int quantidade) {
        return ler(em -> em.createQuery(
                "select c from Campanha c where c.dataEnvio is not null order by c.dataEnvio desc", Campanha.class)
                .setMaxResults(quantidade).getResultList());
    }

    public static void removerComHistorico(Long id) {
        gravar(em -> {
            em.createQuery("delete from EventoEnvio e where e.idCampanha = :id").setParameter("id", id).executeUpdate();
            em.createQuery("delete from Envio e where e.campanha.id = :id").setParameter("id", id).executeUpdate();
            Campanha c = em.find(Campanha.class, id);
            if (c != null) {
                em.remove(c);
            }
            return null;
        });
    }

    public static List<Envio> salvarEnvios(List<Envio> envios) {
        return gravar(em -> {
            for (int i = 0; i < envios.size(); i++) {
                envios.set(i, em.merge(envios.get(i)));
            }
            return envios;
        });
    }

    public static List<Envio> envios(Long idCampanha) {
        return ler(em -> em.createQuery(
                "select e from Envio e where e.campanha.id = :id order by e.canal, e.nomeDestinatario", Envio.class)
                .setParameter("id", idCampanha).getResultList());
    }

    public static Envio envioPorToken(String token) {
        return ler(em -> em.createQuery("select e from Envio e join fetch e.campanha where e.tokenRastreio = :t", Envio.class)
                .setParameter("t", token).getResultStream().findFirst().orElse(null));
    }

    public static long contarEnvios(Collection<Long> idsCampanhas, Envio.Canal canal, Collection<Envio.Status> status) {
        if (idsCampanhas.isEmpty()) {
            return 0;
        }
        return ler(em -> {
            String jpql = "select count(e) from Envio e where e.campanha.id in (:ids) and e.status in (:status)"
                    + (canal == null ? "" : " and e.canal = :canal");
            var query = em.createQuery(jpql, Long.class).setParameter("ids", idsCampanhas).setParameter("status", status);
            if (canal != null) {
                query.setParameter("canal", canal);
            }
            return query.getSingleResult();
        });
    }

    public static long contarSaidasDesde(Envio.Canal canal, LocalDateTime desde) {
        return ler(em -> {
            String jpql = "select count(e) from Envio e where e.status in (:saiu) and e.dataEnvio >= :desde"
                    + (canal == null ? "" : " and e.canal = :canal");
            var query = em.createQuery(jpql, Long.class)
                    .setParameter("saiu", List.of(Envio.Status.ENVIADO, Envio.Status.SIMULADO))
                    .setParameter("desde", desde);
            if (canal != null) {
                query.setParameter("canal", canal);
            }
            return query.getSingleResult();
        });
    }

    public static long contarPessoasAlcancadas(Collection<Long> idsCampanhas) {
        if (idsCampanhas.isEmpty()) {
            return 0;
        }
        return ler(em -> em.createQuery("select count(distinct coalesce(e.cpf, cast(e.id as string))) from Envio e "
                + "where e.campanha.id in (:ids) and e.status in (:saiu)", Long.class)
                .setParameter("ids", idsCampanhas)
                .setParameter("saiu", List.of(Envio.Status.ENVIADO, Envio.Status.SIMULADO))
                .getSingleResult());
    }

    public static int registrarEventos(List<EventoEnvio> eventos) {
        if (eventos.isEmpty()) {
            return 0;
        }
        return gravar(em -> {
            List<String> chaves = new ArrayList<>();
            eventos.forEach(e -> chaves.add(e.getChave()));
            Set<String> existentes = new HashSet<>();
            for (int i = 0; i < chaves.size(); i += 500) {
                existentes.addAll(em.createQuery("select e.chave from EventoEnvio e where e.chave in (:c)", String.class)
                        .setParameter("c", chaves.subList(i, Math.min(chaves.size(), i + 500))).getResultList());
            }
            int novos = 0;
            for (EventoEnvio e : eventos) {
                if (existentes.add(e.getChave())) {
                    em.persist(e);
                    novos++;
                }
            }
            return novos;
        });
    }

    public static List<EventoEnvio> eventos(Collection<Long> idsCampanhas, LocalDateTime de, LocalDateTime ate) {
        if (idsCampanhas.isEmpty()) {
            return new ArrayList<>();
        }
        return ler(em -> {
            String jpql = "select e from EventoEnvio e where e.idCampanha in (:ids)"
                    + (de == null ? "" : " and e.data >= :de") + (ate == null ? "" : " and e.data <= :ate");
            var query = em.createQuery(jpql, EventoEnvio.class).setParameter("ids", idsCampanhas);
            if (de != null) {
                query.setParameter("de", de);
            }
            if (ate != null) {
                query.setParameter("ate", ate);
            }
            return query.getResultList();
        });
    }
}
