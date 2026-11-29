package com.easyclock.app.model;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.ServerTimestamp;

public class Setor {

    private String id;
    private String empresaId;
    private String nome;
    private String nomeNormalizado;
    private boolean ativo = true;
    private String criadoPor;

    @ServerTimestamp
    private Timestamp criadoEm;
    @ServerTimestamp
    private Timestamp atualizadoEm;

    public Setor() {}

    public Setor(String id, String empresaId, String nome, String nomeNormalizado, boolean ativo, String criadoPor) {
        this.id = id;
        this.empresaId = empresaId;
        this.nome = nome;
        this.nomeNormalizado = nomeNormalizado;
        this.ativo = ativo;
        this.criadoPor = criadoPor;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getEmpresaId() {
        return empresaId;
    }

    public void setEmpresaId(String empresaId) {
        this.empresaId = empresaId;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public String getNomeNormalizado() {
        return nomeNormalizado;
    }

    public void setNomeNormalizado(String nomeNormalizado) {
        this.nomeNormalizado = nomeNormalizado;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public void setAtivo(boolean ativo) {
        this.ativo = ativo;
    }

    public String getCriadoPor() {
        return criadoPor;
    }

    public void setCriadoPor(String criadoPor) {
        this.criadoPor = criadoPor;
    }

    public Timestamp getCriadoEm() {
        return criadoEm;
    }

    public void setCriadoEm(Timestamp criadoEm) {
        this.criadoEm = criadoEm;
    }

    public Timestamp getAtualizadoEm() {
        return atualizadoEm;
    }

    public void setAtualizadoEm(Timestamp atualizadoEm) {
        this.atualizadoEm = atualizadoEm;
    }
}
