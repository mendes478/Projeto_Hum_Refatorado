package com.empresa.humcomunicacao.service.importacao;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.empresa.humcomunicacao.dao.ContatoDAO;
import com.empresa.humcomunicacao.model.Contato;
import com.empresa.humcomunicacao.model.Segmento;
import com.empresa.humcomunicacao.service.RegraNegocioException;

import jakarta.persistence.EntityManager;

/** Uma execução da importação: grava a lista inteira em uma única transação. */
public class ImportacaoContatos {

    private final Planilha planilha;
    private final boolean substituir;
    private final ResultadoImportacao resultado;
    private final Set<String> descadastrados = new HashSet<>();
    private final Map<String, Segmento> segmentosPorNome = new HashMap<>();

    public ImportacaoContatos(Planilha planilha, boolean substituir) {
        if (substituir && planilha.getLinhas().isEmpty()) {
            throw new RegraNegocioException("Nenhuma linha do arquivo pode ser importada (todas precisam de CPF válido e de "
                    + "e-mail ou celular). Os contatos atuais não foram substituídos.");
        }
        this.planilha = planilha;
        this.substituir = substituir;
        this.resultado = new ResultadoImportacao(planilha);
    }

    public ResultadoImportacao executar() {
        return ContatoDAO.gravar(em -> {
            if (substituir) {
                removerAtuais(em);
            }
            carregarSegmentos(em);
            planilha.getLinhas().forEach(linha -> importar(em, linha));
            return resultado;
        });
    }

    // Quem pediu para sair continua fora da lista, mesmo que a lista inteira seja trocada.
    private void removerAtuais(EntityManager em) {
        descadastrados.addAll(ContatoDAO.cpfsDescadastrados(em));
        ContatoDAO.removerTodos(em);
        em.flush();
        em.clear();
    }

    private void carregarSegmentos(EntityManager em) {
        em.createQuery("from Segmento", Segmento.class).getResultList()
                .forEach(s -> segmentosPorNome.put(chave(s.getNome().trim()), s));
    }

    private void importar(EntityManager em, Planilha.Linha linha) {
        Contato existente = em.find(Contato.class, linha.cpf);
        Contato contato = existente != null ? existente : novoContato(linha.cpf);
        preencher(em, contato, linha);
        if (contato.isDescadastrado()) {
            resultado.contarDescadastradoMantido();
        }
        if (existente != null) {
            resultado.contarAtualizado();
        } else {
            em.persist(contato);
            resultado.contarNovo();
        }
    }

    private Contato novoContato(String cpf) {
        Contato contato = new Contato();
        contato.setCPF(cpf);
        return contato;
    }

    private void preencher(EntityManager em, Contato contato, Planilha.Linha linha) {
        contato.setNome(linha.nome);
        if (linha.telefone != null) {
            contato.setTelefone(linha.telefone);
        }
        contato.adicionarEmail(linha.email);
        linha.segmentos.forEach(nome -> contato.adicionarSegmento(segmento(em, nome)));
        if (descadastrados.contains(linha.cpf)) {
            contato.descadastrar();
        }
    }

    private Segmento segmento(EntityManager em, String nome) {
        return segmentosPorNome.computeIfAbsent(chave(nome), k -> {
            Segmento novo = new Segmento(null, nome);
            em.persist(novo);
            resultado.contarSegmentoCriado();
            return novo;
        });
    }

    private static String chave(String nomeSegmento) {
        return nomeSegmento.toLowerCase(Locale.ROOT);
    }
}
