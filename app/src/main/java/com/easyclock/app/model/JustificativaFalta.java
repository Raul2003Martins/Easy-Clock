package com.easyclock.app.model;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.ServerTimestamp;

import java.util.ArrayList;
import java.util.List;

public class JustificativaFalta {

    private String id;
    private String funcionarioId;
    private String empresaId;
    private String nomeFuncionario;
    private String dataFalta;         // YYYY-MM-DD
    private String dataFaltaExibicao; // dd/MM/yyyy
    private String descricao;
    private String status;            // PENDENTE, APROVADO, RECUSADO
    private List<AnexoItem> anexos = new ArrayList<>();

    @ServerTimestamp
    private Timestamp dataSolicitacao;
    private Timestamp dataResposta;
    private String rhUid;
    private String respostaRh;

    public JustificativaFalta() {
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

    public String getDataFalta() {
        return dataFalta;
    }

    public void setDataFalta(String dataFalta) {
        this.dataFalta = dataFalta;
    }

    public String getDataFaltaExibicao() {
        return dataFaltaExibicao;
    }

    public void setDataFaltaExibicao(String dataFaltaExibicao) {
        this.dataFaltaExibicao = dataFaltaExibicao;
    }

    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        this.descricao = descricao;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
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
