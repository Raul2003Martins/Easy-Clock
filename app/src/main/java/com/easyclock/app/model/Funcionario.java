package com.easyclock.app.model;

import com.google.firebase.Timestamp;

public class Funcionario extends Usuario {

    private String empresaId;
    private String perfil;
    private String cargo;
    private String setorId;
    private String matricula;
    private Timestamp dataAdmissao;
    private String faceId;
    private String jornadaId;
    private boolean reconhecimentoFacialCadastrado;
    private boolean solicitacaoRecadastroAutorizada;
    private boolean solicitacaoRecadastroPendente;
    private String fotoPerfilPath;
    private Timestamp criadoEm;
    private Timestamp desligadoEm;
    private String desligadoPorRh;

    public Funcionario() {
        super();
    }

    public Funcionario(
            String uid,
            String nome,
            String email,
            String status,
            String empresaId,
            String perfil,
            String cargo,
            String setorId,
            String matricula,
            Timestamp dataAdmissao,
            String faceId,
            Timestamp criadoEm) {

        super(uid, nome, email, status);

        this.empresaId = empresaId;
        this.perfil = perfil;
        this.cargo = cargo;
        this.setorId = setorId;
        this.matricula = matricula;
        this.dataAdmissao = dataAdmissao;
        this.faceId = faceId;
        this.criadoEm = criadoEm;
    }

    public String getEmpresaId() {
        return empresaId;
    }

    public void setEmpresaId(String empresaId) {
        this.empresaId = empresaId;
    }

    public String getPerfil() {
        return perfil;
    }

    public void setPerfil(String perfil) {
        this.perfil = perfil;
    }

    public String getCargo() {
        return cargo;
    }

    public void setCargo(String cargo) {
        this.cargo = cargo;
    }

    public String getSetorId() {
        return setorId;
    }

    public void setSetorId(String setorId) {
        this.setorId = setorId;
    }

    public String getMatricula() {
        return matricula;
    }

    public void setMatricula(String matricula) {
        this.matricula = matricula;
    }

    public Timestamp getDataAdmissao() {
        return dataAdmissao;
    }

    public void setDataAdmissao(Timestamp dataAdmissao) {
        this.dataAdmissao = dataAdmissao;
    }

    public String getFaceId() {
        return faceId;
    }

    public void setFaceId(String faceId) {
        this.faceId = faceId;
    }

    public String getJornadaId() {
        return jornadaId;
    }

    public void setJornadaId(String jornadaId) {
        this.jornadaId = jornadaId;
    }

    public Timestamp getCriadoEm() {
        return criadoEm;
    }

    public void setCriadoEm(Timestamp criadoEm) {
        this.criadoEm = criadoEm;
    }

    public boolean isReconhecimentoFacialCadastrado() {
        return reconhecimentoFacialCadastrado;
    }

    public void setReconhecimentoFacialCadastrado(boolean reconhecimentoFacialCadastrado) {
        this.reconhecimentoFacialCadastrado = reconhecimentoFacialCadastrado;
    }

    public boolean isSolicitacaoRecadastroAutorizada() {
        return solicitacaoRecadastroAutorizada;
    }

    public void setSolicitacaoRecadastroAutorizada(boolean solicitacaoRecadastroAutorizada) {
        this.solicitacaoRecadastroAutorizada = solicitacaoRecadastroAutorizada;
    }

    public boolean isSolicitacaoRecadastroPendente() {
        return solicitacaoRecadastroPendente;
    }

    public void setSolicitacaoRecadastroPendente(boolean solicitacaoRecadastroPendente) {
        this.solicitacaoRecadastroPendente = solicitacaoRecadastroPendente;
    }

    public String getFotoPerfilPath() {
        return fotoPerfilPath;
    }

    public void setFotoPerfilPath(String fotoPerfilPath) {
        this.fotoPerfilPath = fotoPerfilPath;
    }

    public Timestamp getDesligadoEm() {
        return desligadoEm;
    }

    public void setDesligadoEm(Timestamp desligadoEm) {
        this.desligadoEm = desligadoEm;
    }

    public String getDesligadoPorRh() {
        return desligadoPorRh;
    }

    public void setDesligadoPorRh(String desligadoPorRh) {
        this.desligadoPorRh = desligadoPorRh;
    }
}
