package com.empresa.humcomunicacao.service.relatorio;

/** Um formato de arquivo para o relatório. */
public interface ExportadorRelatorio {

    byte[] gerar(DadosRelatorio dados);

    String getTipoConteudo();

    String getExtensao();

    default String nomeArquivo(DadosRelatorio dados) {
        return "relatorio-hum-" + dados.getIdentificacao() + "." + getExtensao();
    }
}
