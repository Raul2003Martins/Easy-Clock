package com.easyclock.app.model;

import java.io.Serializable;

public class AnexoItem implements Serializable {

    private static final long serialVersionUID = 1L;

    private String id;
    private String nomeExibicao;
    private String mimeType;
    private long tamanhoBytes;
    private String caminhoStorage;
    private String downloadUrl;
    private String uriLocal;
    private String conteudoBase64;
    private long criadoEm;

    public AnexoItem() {
    }

    public AnexoItem(String id, String nomeExibicao, String mimeType, long tamanhoBytes, String uriLocal) {
        this.id = id;
        this.nomeExibicao = nomeExibicao;
        this.mimeType = mimeType;
        this.tamanhoBytes = tamanhoBytes;
        this.uriLocal = uriLocal;
        this.criadoEm = System.currentTimeMillis();
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getNomeExibicao() {
        return nomeExibicao;
    }

    public void setNomeExibicao(String nomeExibicao) {
        this.nomeExibicao = nomeExibicao;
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

    public long getCriadoEm() {
        return criadoEm;
    }

    public void setCriadoEm(long criadoEm) {
        this.criadoEm = criadoEm;
    }

    public boolean isPdf() {
        return mimeType != null && mimeType.equalsIgnoreCase("application/pdf");
    }

    public boolean isImagem() {
        return mimeType != null && mimeType.toLowerCase().startsWith("image/");
    }
}
