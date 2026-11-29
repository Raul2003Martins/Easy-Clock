package com.easyclock.app.model;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.ServerTimestamp;

import java.util.ArrayList;
import java.util.List;

public class Ferias {

    private String id;
    private String funcionarioId;
    private String empresaId;
    private String nomeFuncionario;
    private String dataInicio;         // YYYY-MM-DD
    private String dataFim;            // YYYY-MM-DD
    private String dataInicioExibicao; // dd/MM/yyyy
    private String dataFimExibicao;    // dd/MM/yyyy
    private int quantidadeDias;
    private String observacoes;
    private String status;             // PENDENTE, APROVADO, RECUSADO
    private String tipoSolicitacao = "FERIAS_CONVENCIONAL"; // FERIAS_CONVENCIONAL ou ABONO_PECUNIARIO
    private String periodoAquisitivo;  // dd/MM/yyyy - dd/MM/yyyy ou 2025/2026
    private List<AnexoItem> anexos = new ArrayList<>();

    @ServerTimestamp
    private Timestamp dataSolicitacao;
    private Timestamp dataResposta;
    private String rhUid;
    private String respostaRh;

    public Ferias() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getFuncionarioId() {
        return funcionarioId;
    }

    public void setFuncionarioId(String funcionarioId) {
        this.funcionarioId = funcionarioId;
    }

    public String getEmpresaId() {
        return empresaId;
    }

    public void setEmpresaId(String empresaId) {
        this.empresaId = empresaId;
    }

    public String getNomeFuncionario() {
        return nomeFuncionario;
    }

    public void setNomeFuncionario(String nomeFuncionario) {
        this.nomeFuncionario = nomeFuncionario;
    }

    public String getDataInicio() {
        return dataInicio;
    }

    public void setDataInicio(String dataInicio) {
        this.dataInicio = dataInicio;
    }

    public String getDataFim() {
        return dataFim;
    }

    public void setDataFim(String dataFim) {
        this.dataFim = dataFim;
    }

    public String getDataInicioExibicao() {
        return dataInicioExibicao;
    }

    public void setDataInicioExibicao(String dataInicioExibicao) {
        this.dataInicioExibicao = dataInicioExibicao;
    }

    public String getDataFimExibicao() {
        return dataFimExibicao;
    }

    public void setDataFimExibicao(String dataFimExibicao) {
        this.dataFimExibicao = dataFimExibicao;
    }

    public int getQuantidadeDias() {
        return quantidadeDias;
    }

    public void setQuantidadeDias(int quantidadeDias) {
        this.quantidadeDias = quantidadeDias;
    }

    public String getObservacoes() {
        return observacoes;
    }

    public void setObservacoes(String observacoes) {
        this.observacoes = observacoes;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getTipoSolicitacao() {
        return tipoSolicitacao != null ? tipoSolicitacao : "FERIAS_CONVENCIONAL";
    }

    public void setTipoSolicitacao(String tipoSolicitacao) {
        this.tipoSolicitacao = tipoSolicitacao;
    }

    public String getPeriodoAquisitivo() {
        return periodoAquisitivo;
    }

    public void setPeriodoAquisitivo(String periodoAquisitivo) {
        this.periodoAquisitivo = periodoAquisitivo;
    }

    public List<AnexoItem> getAnexos() {
        return anexos;
    }

    public void setAnexos(List<AnexoItem> anexos) {
        this.anexos = anexos != null ? anexos : new ArrayList<>();
    }

    public Timestamp getDataSolicitacao() {
        return dataSolicitacao;
    }

    public void setDataSolicitacao(Timestamp dataSolicitacao) {
        this.dataSolicitacao = dataSolicitacao;
    }

    public Timestamp getDataResposta() {
        return dataResposta;
    }

    public void setDataResposta(Timestamp dataResposta) {
        this.dataResposta = dataResposta;
    }

    public String getRhUid() {
        return rhUid;
    }

    public void setRhUid(String rhUid) {
        this.rhUid = rhUid;
    }

    public String getRespostaRh() {
        return respostaRh;
    }

    public void setRespostaRh(String respostaRh) {
        this.respostaRh = respostaRh;
    }
}
