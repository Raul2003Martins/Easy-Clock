package com.easyclock.app.model;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.ServerTimestamp;

import java.io.Serializable;

public class Holerite implements Serializable {

    private static final long serialVersionUID = 1L;

    private String id;
    private String funcionarioId;
    private String empresaId;
    private String nomeFuncionario;
    private int mesReferencia;
    private int anoReferencia;
    private String mesAnoExibicao; // e.g. Novembro / 2026
    private String nomeArquivo;
    private String mimeType = "application/pdf";
    private long tamanhoBytes;
    private String caminhoStorage;
    private String downloadUrl;
    private String uriLocal;
    private String conteudoBase64;
    private String rhUid;
    private String status; // "ATIVO", "CANCELADO"
    private Timestamp canceladoEm;
    private String canceladoPorRh;
    private String motivoCancelamento;

    @ServerTimestamp
    private Timestamp criadoEm;

    public Holerite() {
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

    public int getMesReferencia() {
        return mesReferencia;
    }

    public void setMesReferencia(int mesReferencia) {
        this.mesReferencia = mesReferencia;
    }

    public int getAnoReferencia() {
        return anoReferencia;
    }

    public void setAnoReferencia(int anoReferencia) {
        this.anoReferencia = anoReferencia;
    }

    public String getMesAnoExibicao() {
        return mesAnoExibicao;
    }

    public void setMesAnoExibicao(String mesAnoExibicao) {
        this.mesAnoExibicao = mesAnoExibicao;
    }

    public String getNomeArquivo() {
        return nomeArquivo;
    }

    public void setNomeArquivo(String nomeArquivo) {
        this.nomeArquivo = nomeArquivo;
    }

    public String getMimeType() {
        return mimeType;
    }

    public void setMimeType(String mimeType) {
        this.mimeType = mimeType;
    }

    public long getTamanhoBytes() {
        return tamanhoBytes;
    }

    public void setTamanhoBytes(long tamanhoBytes) {
        this.tamanhoBytes = tamanhoBytes;
    }

    public String getCaminhoStorage() {
        return caminhoStorage;
    }

    public void setCaminhoStorage(String caminhoStorage) {
        this.caminhoStorage = caminhoStorage;
    }

    public String getDownloadUrl() {
        return downloadUrl;
    }

    public void setDownloadUrl(String downloadUrl) {
        this.downloadUrl = downloadUrl;
    }

    public String getUriLocal() {
        return uriLocal;
    }

    public void setUriLocal(String uriLocal) {
        this.uriLocal = uriLocal;
    }

    public String getConteudoBase64() {
        return conteudoBase64;
    }

    public void setConteudoBase64(String conteudoBase64) {
        this.conteudoBase64 = conteudoBase64;
    }

    public String getRhUid() {
        return rhUid;
    }

    public void setRhUid(String rhUid) {
        this.rhUid = rhUid;
    }

    public Timestamp getCriadoEm() {
        return criadoEm;
    }

    public void setCriadoEm(Timestamp criadoEm) {
        this.criadoEm = criadoEm;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Timestamp getCanceladoEm() {
        return canceladoEm;
    }

    public void setCanceladoEm(Timestamp canceladoEm) {
        this.canceladoEm = canceladoEm;
    }

    public String getCanceladoPorRh() {
        return canceladoPorRh;
    }

    public void setCanceladoPorRh(String canceladoPorRh) {
        this.canceladoPorRh = canceladoPorRh;
    }

    public String getMotivoCancelamento() {
        return motivoCancelamento;
    }

    public void setMotivoCancelamento(String motivoCancelamento) {
        this.motivoCancelamento = motivoCancelamento;
    }
}
