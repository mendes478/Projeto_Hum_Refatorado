package com.empresa.humcomunicacao.service.importacao;

import java.util.List;

/** O que aconteceu em uma importação, para mostrar ao gestor. */
public class ResultadoImportacao {

    private final int recusados;
    private final List<String> avisos;
    private final byte[] planilhaRecusadas;
    private int novos;
    private int atualizados;
    private int segmentosCriados;
    private int descadastradosMantidos;

    ResultadoImportacao(Planilha planilha) {
        this.recusados = planilha.getRecusadas().size();
        this.avisos = List.copyOf(planilha.getAvisos());
        this.planilhaRecusadas = planilha.recusadasExcel();
    }

    void contarNovo() { novos++; }
    void contarAtualizado() { atualizados++; }
    void contarSegmentoCriado() { segmentosCriados++; }
    void contarDescadastradoMantido() { descadastradosMantidos++; }

    public int getNovos() { return novos; }
    public int getAtualizados() { return atualizados; }
    public int getImportados() { return novos + atualizados; }
    public int getRecusados() { return recusados; }
    public int getSegmentosCriados() { return segmentosCriados; }
    public int getDescadastradosMantidos() { return descadastradosMantidos; }
    public List<String> getAvisos() { return avisos; }
    public boolean isTemRecusadas() { return planilhaRecusadas != null; }
    public byte[] getPlanilhaRecusadas() { return planilhaRecusadas; }

    public String getMensagem() {
        String m = getImportados() + " contato(s) importado(s): " + novos + " novo(s), " + atualizados + " atualizado(s)";
        if (recusados > 0) {
            m += ", " + recusados + " linha(s) recusada(s)";
        }
        if (segmentosCriados > 0) {
            m += ", " + segmentosCriados + " segmento(s) criado(s)";
        }
        if (descadastradosMantidos > 0) {
            m += ". " + descadastradosMantidos + " contato(s) descadastrado(s) continuam sem receber mensagens";
        }
        return m + ".";
    }
}
