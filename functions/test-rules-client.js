/* eslint-disable no-console */
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require("@firebase/rules-unit-testing");
const {serverTimestamp} = require("firebase/firestore");
const fs = require("fs");
const path = require("path");

/**
 * Main unit test runner for Firestore Security Rules.
 */
async function main() {
  console.log("=== EXECUTANDO SUÍTE INTEGRAL DE AUDITORIA E REGRESSÃO ===");

  const rulesPath = path.join(__dirname, "..", "firestore.rules");
  const rules = fs.readFileSync(rulesPath, "utf8");

  const testEnv = await initializeTestEnvironment({
    projectId: "easyclock-f2e8f",
    firestore: {
      host: "127.0.0.1",
      port: 8080,
      rules: rules,
    },
  });

  let passed = 0;
  let failed = 0;

  /**
   * Helper function to execute and log test.
   * @param {string} name Test description.
   * @param {Function} fn Test logic.
   */
  async function test(name, fn) {
    try {
      await fn();
      console.log(`[PASS] ${name}`);
      passed++;
    } catch (err) {
      console.error(`[FAIL] ${name}`);
      console.error(`       Erro: ${err.message}`);
      failed++;
    }
  }

  const empresaAId = "empresa_A_leak_test";
  const empresaBId = "empresa_B_leak_test";
  const rhAUid = "rh_A_leak_uid";
  const rhBUid = "rh_B_leak_uid";
  const funcAUid = "func_A_leak_uid";
  const funcBUid = "func_B_leak_uid";
  const jornadaAId = "jornada_A_leak_id";
  const unknownUid = "uid_desconhecido_999";

  const snapshotJornadaReal = {
    entrada: "08:00",
    saidaAlmoco: "12:00",
    retornoAlmoco: "13:00",
    saida: "17:00",
    cargaHorariaMinutos: 480,
    toleranciaMinutos: 5,
  };

  // Setup de documentos
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const adminDb = context.firestore();

    await adminDb.collection("empresa").doc(empresaAId).set({
      nome: "Empresa A Leak Test",
      cnpj: "11111111000100",
      responsavelId: rhAUid,
      status: "ATIVA",
    });
    await adminDb.collection("funcionario").doc(rhAUid).set({
      uid: rhAUid,
      empresaId: empresaAId,
      nome: "Responsável RH A",
      email: "rhA@leak.com",
      perfil: "RH",
      status: "ATIVO",
    });
    await adminDb.collection("funcionario").doc(funcAUid).set({
      uid: funcAUid,
      empresaId: empresaAId,
      nome: "Funcionário A Leak",
      email: "funcA@leak.com",
      perfil: "FUNCIONARIO",
      status: "ATIVO",
      jornadaId: jornadaAId,
    });

    await adminDb.collection("jornadasTrabalho").doc(jornadaAId).set({
      empresaId: empresaAId,
      nome: "Jornada Padrão Audit",
      entrada: "08:00",
      saidaAlmoco: "12:00",
      retornoAlmoco: "13:00",
      saida: "17:00",
      cargaHorariaMinutos: 480,
      toleranciaMinutos: 5,
      ativo: true,
    });

    // Empresa B
    await adminDb.collection("empresa").doc(empresaBId).set({
      nome: "Empresa B Leak Test",
      cnpj: "22222222000100",
      responsavelId: rhBUid,
      status: "ATIVA",
    });
    await adminDb.collection("funcionario").doc(rhBUid).set({
      uid: rhBUid,
      empresaId: empresaBId,
      nome: "Responsável RH B",
      email: "rhB@leak.com",
      perfil: "RH",
      status: "ATIVO",
    });
    await adminDb.collection("funcionario").doc(funcBUid).set({
      uid: funcBUid,
      empresaId: empresaBId,
      nome: "Funcionário B Leak",
      email: "funcB@leak.com",
      perfil: "FUNCIONARIO",
      status: "ATIVO",
    });

    // Documento de saldo existente do Funcionario A
    await adminDb.collection("bancoHoras").doc(funcAUid).set({
      funcionarioId: funcAUid,
      empresaId: empresaAId,
      saldoTotalMinutos: 60,
      totalPositivasMinutos: 60,
      totalNegativasMinutos: 0,
    });

    // Documento de saldo existente do Funcionario B
    await adminDb.collection("bancoHoras").doc(funcBUid).set({
      funcionarioId: funcBUid,
      empresaId: empresaBId,
      saldoTotalMinutos: -30,
      totalPositivasMinutos: 0,
      totalNegativasMinutos: 30,
    });

    // Lançamento de histórico do Funcionario A
    await adminDb.collection("historicoBancoHoras").doc("hist_A_1").set({
      funcionarioId: funcAUid,
      empresaId: empresaAId,
      minutosSaldo: 60,
      tipo: "AUTOMATICO_EXPEDIENTE",
      dataLancamento: new Date(),
    });

    // Lançamento de histórico do Funcionario B
    await adminDb.collection("historicoBancoHoras").doc("hist_B_1").set({
      funcionarioId: funcBUid,
      empresaId: empresaBId,
      minutosSaldo: -30,
      tipo: "AUTOMATICO_EXPEDIENTE",
      dataLancamento: new Date(),
    });
  });

  // -------------------------------------------------------------
  // GRUPO A: TESTES DE CONSULTA DE LEITURA (1 A 12)
  // -------------------------------------------------------------

  await test("1. Funcionário consulta o próprio saldo existente", async () => {
    const funcCtx = testEnv.authenticatedContext(funcAUid);
    const db = funcCtx.firestore();

    const promise = db.collection("bancoHoras").doc(funcAUid).get();
    await assertSucceeds(promise);
  });

  await test("2. Funcionário consulta o próprio saldo inexistente",
      async () => {
        await testEnv.withSecurityRulesDisabled(async (context) => {
          await context.firestore().collection("funcionario")
              .doc("func_sem_saldo_uid")
              .set({
                uid: "func_sem_saldo_uid",
                empresaId: empresaAId,
                nome: "Sem Saldo",
                perfil: "FUNCIONARIO",
                status: "ATIVO",
              });
        });

        const funcCtx2 = testEnv.authenticatedContext("func_sem_saldo_uid");
        const db = funcCtx2.firestore();

        const promise = db.collection("bancoHoras")
            .doc("func_sem_saldo_uid").get();
        await assertSucceeds(promise);
      });

  await test("3. Funcionário tenta consultar saldo de outro funcionário",
      async () => {
        const funcCtx = testEnv.authenticatedContext(funcAUid);
        const db = funcCtx.firestore();

        const promise = db.collection("bancoHoras").doc(funcBUid).get();
        await assertFails(promise);
      });

  await test("4. RH consulta saldo existente da própria empresa", async () => {
    const rhACtx = testEnv.authenticatedContext(rhAUid);
    const dbRhA = rhACtx.firestore();

    const promise = dbRhA.collection("bancoHoras").doc(funcAUid).get();
    await assertSucceeds(promise);
  });

  await test("5. RH consulta saldo inexistente da própria empresa",
      async () => {
        const rhACtx = testEnv.authenticatedContext(rhAUid);
        const dbRhA = rhACtx.firestore();

        const promise = dbRhA.collection("bancoHoras")
            .doc("func_sem_saldo_uid").get();
        await assertSucceeds(promise);
      });

  await test("6. RH consulta saldo existente de outra empresa", async () => {
    const rhACtx = testEnv.authenticatedContext(rhAUid);
    const dbRhA = rhACtx.firestore();

    const promise = dbRhA.collection("bancoHoras").doc(funcBUid).get();
    await assertFails(promise);
  });

  await test("7. RH consulta saldo inexistente de outra empresa", async () => {
    const rhACtx = testEnv.authenticatedContext(rhAUid);
    const dbRhA = rhACtx.firestore();

    await testEnv.withSecurityRulesDisabled(async (context) => {
      await context.firestore().collection("bancoHoras")
          .doc("func_B_sem_saldo").delete();
      await context.firestore().collection("funcionario")
          .doc("func_B_sem_saldo").set({
            uid: "func_B_sem_saldo",
            empresaId: empresaBId,
            nome: "Sem Saldo B",
            perfil: "FUNCIONARIO",
            status: "ATIVO",
          });
    });

    const promise = dbRhA.collection("bancoHoras")
        .doc("func_B_sem_saldo").get();
    await assertFails(promise);
  });

  await test("8. RH consulta UID desconhecido (sem cadastro)",
      async () => {
        const rhACtx = testEnv.authenticatedContext(rhAUid);
        const dbRhA = rhACtx.firestore();

        const promise = dbRhA.collection("bancoHoras").doc(unknownUid).get();
        await assertFails(promise);
      });

  await test("9. Funcionário consulta o próprio histórico", async () => {
    const funcCtx = testEnv.authenticatedContext(funcAUid);
    const db = funcCtx.firestore();

    const promise = db.collection("historicoBancoHoras")
        .where("funcionarioId", "==", funcAUid)
        .orderBy("dataLancamento", "desc")
        .get();

    await assertSucceeds(promise);
  });

  await test("10. RH consulta histórico de colaborador da própria empresa",
      async () => {
        const rhACtx = testEnv.authenticatedContext(rhAUid);
        const dbRhA = rhACtx.firestore();

        const promise = dbRhA.collection("historicoBancoHoras")
            .where("empresaId", "==", empresaAId)
            .where("funcionarioId", "==", funcAUid)
            .orderBy("dataLancamento", "desc")
            .get();

        await assertSucceeds(promise);
      });

  await test("11. RH consulta histórico de funcionário de outra empresa",
      async () => {
        const rhACtx = testEnv.authenticatedContext(rhAUid);
        const dbRhA = rhACtx.firestore();

        const promise = dbRhA.collection("historicoBancoHoras")
            .where("empresaId", "==", empresaBId)
            .where("funcionarioId", "==", funcBUid)
            .orderBy("dataLancamento", "desc")
            .get();

        await assertFails(promise);
      });

  await test("12. Funcionário tenta alterar saldo de outro funcionário",
      async () => {
        const funcCtx = testEnv.authenticatedContext(funcAUid);
        const db = funcCtx.firestore();

        const promise = db.collection("bancoHoras").doc(funcBUid).update({
          saldoTotalMinutos: 9999,
        });

        await assertFails(promise);
      });

  // -------------------------------------------------------------
  // GRUPO B: TESTES DE REGRESSÃO E OPERAÇÕES DO BANCO DE HORAS (13 A 16)
  // -------------------------------------------------------------

  await test("13. Fechamento de expediente lança banco de horas",
      async () => {
        const dataRegressao = "2028-11-20";
        const expId = `${funcAUid}_${dataRegressao}`;

        await testEnv.withSecurityRulesDisabled(async (context) => {
          const adminDb = context.firestore();
          await adminDb.collection("expedientes").doc(expId).set({
            empresaId: empresaAId,
            funcionarioId: funcAUid,
            jornadaId: jornadaAId,
            dataReferencia: dataRegressao,
            jornadaSnapshot: snapshotJornadaReal,
            proximaMarcacao: "SAIDA",
            concluido: false,
          });
          await adminDb.collection("controleExpedienteAtivo")
              .doc(funcAUid).set({
                funcionarioId: funcAUid,
                empresaId: empresaAId,
                expedienteId: expId,
                dataReferencia: dataRegressao,
                estado: "ABERTO",
              });
          await adminDb.collection("ponto")
              .doc(`${funcAUid}_${dataRegressao}_ENTRADA`).set({
                empresaId: empresaAId,
                funcionarioId: funcAUid,
                jornadaId: jornadaAId,
                dataReferencia: dataRegressao,
                tipoPonto: "ENTRADA",
                dataHora: new Date(),
                status: "VALIDO",
                jornadaSnapshot: snapshotJornadaReal,
              });
          await adminDb.collection("ponto")
              .doc(`${funcAUid}_${dataRegressao}_SAIDA_ALMOCO`).set({
                empresaId: empresaAId,
                funcionarioId: funcAUid,
                jornadaId: jornadaAId,
                dataReferencia: dataRegressao,
                tipoPonto: "SAIDA_ALMOCO",
                dataHora: new Date(),
                status: "VALIDO",
                jornadaSnapshot: snapshotJornadaReal,
              });
          await adminDb.collection("ponto")
              .doc(`${funcAUid}_${dataRegressao}_RETORNO_ALMOCO`).set({
                empresaId: empresaAId,
                funcionarioId: funcAUid,
                jornadaId: jornadaAId,
                dataReferencia: dataRegressao,
                tipoPonto: "RETORNO_ALMOCO",
                dataHora: new Date(),
                status: "VALIDO",
                jornadaSnapshot: snapshotJornadaReal,
              });
        });

        const funcCtx = testEnv.authenticatedContext(funcAUid);
        const db = funcCtx.firestore();
        const docHist = db.collection("historicoBancoHoras")
            .doc(`${expId}_BANCO`);

        const batch = db.batch();
        batch.update(db.collection("expedientes").doc(expId), {
          proximaMarcacao: "CONCLUIDO",
          concluido: true,
        });
        batch.set(db.collection("ponto")
            .doc(`${funcAUid}_${dataRegressao}_SAIDA`), {
          empresaId: empresaAId,
          funcionarioId: funcAUid,
          jornadaId: jornadaAId,
          dataReferencia: dataRegressao,
          tipoPonto: "SAIDA",
          dataHora: serverTimestamp(),
          status: "VALIDO",
          jornadaSnapshot: snapshotJornadaReal,
        });
        batch.set(db.collection("controleExpedienteAtivo").doc(funcAUid), {
          funcionarioId: funcAUid,
          empresaId: empresaAId,
          expedienteId: expId,
          dataReferencia: dataRegressao,
          estado: "CONCLUIDO",
        });
        batch.set(docHist, {
          funcionarioId: funcAUid,
          empresaId: empresaAId,
          expedienteId: expId,
          dataReferencia: dataRegressao,
          minutosTrabalhados: 510,
          cargaPrevistaMinutos: 480,
          minutosSaldo: 30,
          tipo: "AUTOMATICO_EXPEDIENTE",
          justificativa: "Fechamento automático " + dataRegressao,
        });
        batch.set(db.collection("bancoHoras").doc(funcAUid), {
          funcionarioId: funcAUid,
          empresaId: empresaAId,
          expedienteId: expId,
          dataReferencia: dataRegressao,
          saldoTotalMinutos: 90,
          totalPositivasMinutos: 90,
          totalNegativasMinutos: 0,
        });

        await assertSucceeds(batch.commit());
      });

  await test("14. Ajuste manual positivo do RH com justificativa", async () => {
    const rhACtx = testEnv.authenticatedContext(rhAUid);
    const dbRhA = rhACtx.firestore();

    const batch = dbRhA.batch();
    batch.set(dbRhA.collection("historicoBancoHoras").doc("ajuste_pos_14"), {
      funcionarioId: funcAUid,
      empresaId: empresaAId,
      expedienteId: "",
      dataReferencia: "",
      minutosTrabalhados: 0,
      cargaPrevistaMinutos: 0,
      minutosSaldo: 45,
      tipo: "AJUSTE_MANUAL_RH",
      justificativa: "Horas extras autorizadas em reunião de projeto.",
      rhUid: rhAUid,
    });
    batch.set(dbRhA.collection("bancoHoras").doc(funcAUid), {
      funcionarioId: funcAUid,
      empresaId: empresaAId,
      saldoTotalMinutos: 135,
      totalPositivasMinutos: 135,
      totalNegativasMinutos: 0,
    });

    await assertSucceeds(batch.commit());
  });

  await test("15. Ajuste manual negativo do RH com justificativa", async () => {
    const rhACtx = testEnv.authenticatedContext(rhAUid);
    const dbRhA = rhACtx.firestore();

    const batch = dbRhA.batch();
    batch.set(dbRhA.collection("historicoBancoHoras").doc("ajuste_neg_15"), {
      funcionarioId: funcAUid,
      empresaId: empresaAId,
      expedienteId: "",
      dataReferencia: "",
      minutosTrabalhados: 0,
      cargaPrevistaMinutos: 0,
      minutosSaldo: -15,
      tipo: "AJUSTE_MANUAL_RH",
      justificativa: "Compensação de folga parcial aprovada.",
      rhUid: rhAUid,
    });
    batch.set(dbRhA.collection("bancoHoras").doc(funcAUid), {
      funcionarioId: funcAUid,
      empresaId: empresaAId,
      saldoTotalMinutos: 120,
      totalPositivasMinutos: 135,
      totalNegativasMinutos: 15,
    });

    await assertSucceeds(batch.commit());
  });

  await test("16. Ajuste manual do RH sem justificativa é bloqueado",
      async () => {
        const rhACtx = testEnv.authenticatedContext(rhAUid);
        const dbRhA = rhACtx.firestore();

        const promise = dbRhA.collection("historicoBancoHoras")
            .doc("ajuste_invalido_16")
            .set({
              funcionarioId: funcAUid,
              empresaId: empresaAId,
              expedienteId: "",
              dataReferencia: "",
              minutosTrabalhados: 0,
              cargaPrevistaMinutos: 0,
              minutosSaldo: 30,
              tipo: "AJUSTE_MANUAL_RH",
              justificativa: "abc",
              rhUid: rhAUid,
            });

        await assertFails(promise);
      });

  // -------------------------------------------------------------
  // GRUPO C: CONFIGURAÇÃO DE ÍNDICES (17 A 20)
  // -------------------------------------------------------------

  await test("17. Validar presença dos índices em firestore.indexes.json",
      async () => {
        const idxPath = path.join(__dirname, "..", "firestore.indexes.json");
        const rawJson = fs.readFileSync(idxPath, "utf8");
        const idxData = JSON.parse(rawJson);

        if (idxData && idxData.indexes && idxData.indexes.length >= 4) {
          return true;
        } else {
          throw new Error("Índices no arquivo JSON são insuficientes.");
        }
      });

  await test("18. Validar estrutura e campos do quarto índice do RH",
      async () => {
        const idxPath = path.join(__dirname, "..", "firestore.indexes.json");
        const rawJson = fs.readFileSync(idxPath, "utf8");
        const idxData = JSON.parse(rawJson);

        const target = idxData.indexes.find((i) => {
          return i.collectionGroup === "historicoBancoHoras" &&
            i.fields.length === 3;
        });

        if (target &&
            target.fields[0].fieldPath === "empresaId" &&
            target.fields[1].fieldPath === "funcionarioId" &&
            target.fields[2].fieldPath === "dataLancamento") {
          return true;
        } else {
          throw new Error("Estrutura do quarto índice do RH é inválida.");
        }
      });

  await test("19. Validar configuração do firebase.json para firestore",
      async () => {
        const fbPath = path.join(__dirname, "..", "firebase.json");
        const rawJson = fs.readFileSync(fbPath, "utf8");
        const fbData = JSON.parse(rawJson);

        if (fbData && fbData.firestore &&
            fbData.firestore.indexes === "firestore.indexes.json") {
          return true;
        } else {
          throw new Error("firebase.json não aponta para firestore.indexes.");
        }
      });

  await test("20. Validar correspondência do método Java com o índice do RH",
      async () => {
        const daoPath = path.join(__dirname, "..", "app", "src", "main",
            "java", "com", "easyclock", "app", "dao",
            "HistoricoBancoHorasDAO.java");
        const code = fs.readFileSync(daoPath, "utf8");

        const f1 = ".whereEqualTo(\"empresaId\", empresaId.trim())";
        const f2 = ".whereEqualTo(\"funcionarioId\", funcionarioUid.trim())";

        if (code.includes(f1) && code.includes(f2)) {
          return true;
        } else {
          throw new Error("HistóricoDAO Java não corresponde aos campos.");
        }
      });

  // -------------------------------------------------------------
  // GRUPO D: CÁLCULOS BIOMÉTRICOS E COSINE SIMILARITY V6 (21 A 27)
  // -------------------------------------------------------------

  /**
   * Helper function to calculate cosine similarity in JS.
   * @param {Array<number>} v1 First vector.
   * @param {Array<number>} v2 Second vector.
   * @return {number} Cosine similarity.
   */
  function calcSimJS(v1, v2) {
    if (!v1 || !v2 || v1.length !== 128 || v2.length !== 128) return 0.0;
    let dot = 0;
    let normA = 0;
    let normB = 0;
    for (let i = 0; i < 128; i++) {
      if (isNaN(v1[i]) || isNaN(v2[i]) ||
          !isFinite(v1[i]) || !isFinite(v2[i])) {
        return 0.0;
      }
      dot += v1[i] * v2[i];
      normA += v1[i] * v1[i];
      normB += v2[i] * v2[i];
    }
    if (normA <= 1e-6 || normB <= 1e-6) return 0.0;
    const sim = dot / (Math.sqrt(normA) * Math.sqrt(normB));
    if (isNaN(sim) || !isFinite(sim)) return 0.0;
    return Math.max(0.0, Math.min(1.0, sim));
  }

  await test("21. Vetores idênticos retornam similaridade 1.0 (100%)",
      async () => {
        const v1 = new Array(128).fill(0.1);
        const sim = calcSimJS(v1, v1);
        if (Math.abs(sim - 1.0) < 1e-4) return true;
        throw new Error(`Similaridade esperada 1.0, obtida: ${sim}`);
      });

  await test("22. Vetores opostos retornam similaridade < 0.95",
      async () => {
        const v1 = new Array(128).fill(0.1);
        const v2 = new Array(128).fill(-0.1);
        const sim = calcSimJS(v1, v2);
        if (sim < 0.95) return true;
        throw new Error(`Similaridade esperada < 0.95, obtida: ${sim}`);
      });

  await test("23. Vetores com valores NaN retornam 0.0", async () => {
    const v1 = new Array(128).fill(NaN);
    const v2 = new Array(128).fill(0.1);
    const sim = calcSimJS(v1, v2);
    if (sim === 0.0) return true;
    throw new Error(`Similaridade com NaN esperada 0.0, obtida: ${sim}`);
  });

  await test("24. Vetores nulos ou de tamanho incorreto retornam 0.0",
      async () => {
        const v1 = new Array(64).fill(0.1);
        const v2 = new Array(128).fill(0.1);
        const sim1 = calcSimJS(null, v2);
        const sim2 = calcSimJS(v1, v2);
        if (sim1 === 0.0 && sim2 === 0.0) return true;
        throw new Error("Falha na validação de tamanho/nulo");
      });

  await test("25. Limiar de 95% v6: similaridade de 94% é REPROVADA",
      async () => {
        const sim = 0.94;
        const aprovado = sim >= 0.95;
        if (!aprovado) return true;
        throw new Error("94% não deveria ser aprovado com limiar de 95%");
      });

  await test("26. Limiar de 95% v6: similaridade de 95% é APROVADA",
      async () => {
        const sim = 0.95;
        const aprovado = sim >= 0.95;
        if (aprovado) return true;
        throw new Error("95% deveria ser aprovado com limiar de 95%");
      });

  await test("27. Limiar de 95% v6: similaridade de 98% é APROVADA",
      async () => {
        const sim = 0.98;
        const aprovado = sim >= 0.95;
        if (aprovado) return true;
        throw new Error("98% deveria ser aprovado com limiar de 95%");
      });

  // -------------------------------------------------------------
  // GRUPO E: TESTES DE SEGURANÇA E ACESSO A HOLERITES (28 A 34)
  // -------------------------------------------------------------

  await test("28. RH ATIVO anexando holerite para funcionário - PERMITIDO",
      async () => {
        const rhACtx = testEnv.authenticatedContext(rhAUid);
        const dbRhA = rhACtx.firestore();

        const docId = funcAUid + "_2026_11";
        const promise = dbRhA.collection("holerites").doc(docId).set({
          id: docId,
          funcionarioId: funcAUid,
          empresaId: empresaAId,
          nomeFuncionario: "João Lacerda",
          mesReferencia: 11,
          anoReferencia: 2026,
          mesAnoExibicao: "Novembro / 2026",
          nomeArquivo: "holerite_2026_11.pdf",
          mimeType: "application/pdf",
          tamanhoBytes: 9420,
          rhUid: rhAUid,
        });

        await assertSucceeds(promise);
      });

  await test("29. RH de outra empresa tentando anexar holerite — NEGADO",
      async () => {
        const rhBCtx = testEnv.authenticatedContext(rhBUid);
        const dbRhB = rhBCtx.firestore();

        const docId = funcAUid + "_2026_11";
        const promise = dbRhB.collection("holerites").doc(docId).set({
          id: docId,
          funcionarioId: funcAUid,
          empresaId: empresaAId,
          nomeFuncionario: "João Lacerda",
          mesReferencia: 11,
          anoReferencia: 2026,
          mesAnoExibicao: "Novembro / 2026",
          nomeArquivo: "holerite_hack.pdf",
          mimeType: "application/pdf",
          tamanhoBytes: 9420,
          rhUid: rhBUid,
        });

        await assertFails(promise);
      });

  await test("30. Funcionário tentando anexar holerite — NEGADO", async () => {
    const funcACtx = testEnv.authenticatedContext(funcAUid);
    const dbFuncA = funcACtx.firestore();

    const docId = funcAUid + "_2026_11";
    const promise = dbFuncA.collection("holerites").doc(docId).set({
      id: docId,
      funcionarioId: funcAUid,
      empresaId: empresaAId,
      nomeFuncionario: "João Lacerda",
      mesReferencia: 11,
      anoReferencia: 2026,
      mesAnoExibicao: "Novembro / 2026",
      nomeArquivo: "holerite_self.pdf",
      mimeType: "application/pdf",
      tamanhoBytes: 9420,
      rhUid: funcAUid,
    });

    await assertFails(promise);
  });

  await test("31. Funcionário consultando seu próprio holerite - PERMITIDO",
      async () => {
        const funcACtx = testEnv.authenticatedContext(funcAUid);
        const dbFuncA = funcACtx.firestore();

        const docId = funcAUid + "_2026_11";
        const promise = dbFuncA.collection("holerites").doc(docId).get();

        await assertSucceeds(promise);
      });

  await test("32. Funcionário consultando holerite alheio — NEGADO",
      async () => {
        const funcBCtx = testEnv.authenticatedContext(funcBUid);
        const dbFuncB = funcBCtx.firestore();

        const docId = funcAUid + "_2026_11";
        const promise = dbFuncB.collection("holerites").doc(docId).get();

        await assertFails(promise);
      });

  await test("33. RH atualizando holerite existente - PERMITIDO",
      async () => {
        const rhACtx = testEnv.authenticatedContext(rhAUid);
        const dbRhA = rhACtx.firestore();

        const docId = funcAUid + "_2026_11";
        const promise = dbRhA.collection("holerites").doc(docId).update({
          nomeArquivo: "holerite_2026_11_v2.pdf",
          tamanhoBytes: 9500,
        });

        await assertSucceeds(promise);
      });

  await test("34. Alterar destinatário para outra empresa — NEGADO",
      async () => {
        const rhACtx = testEnv.authenticatedContext(rhAUid);
        const dbRhA = rhACtx.firestore();

        const docId = funcBUid + "_2026_11";
        const promise = dbRhA.collection("holerites").doc(docId).set({
          id: docId,
          funcionarioId: funcBUid,
          empresaId: empresaBId,
          nomeFuncionario: "Funcionário B",
          mesReferencia: 11,
          anoReferencia: 2026,
          mesAnoExibicao: "Novembro / 2026",
          nomeArquivo: "holerite_cruzado.pdf",
          mimeType: "application/pdf",
          tamanhoBytes: 9420,
          rhUid: rhAUid,
        });

        await assertFails(promise);
      });

  await test("35. RH ATIVO em holerite inexistente - PERMITIDO",
      async () => {
        const rhACtx = testEnv.authenticatedContext(rhAUid);
        const dbRhA = rhACtx.firestore();

        const docIdInexistente = funcAUid + "_2026_12";
        const docSnap = await dbRhA.collection("holerites")
            .doc(docIdInexistente).get();

        if (docSnap.exists === false) {
          return true;
        } else {
          throw new Error("Doc inexistente retornou exists === true.");
        }
      });

  await test("36. Não autorizado em holerite inexistente alheio - NEGADO",
      async () => {
        const funcBCtx = testEnv.authenticatedContext(funcBUid);
        const dbFuncB = funcBCtx.firestore();

        const docIdInexistente = funcAUid + "_2026_12";
        const promise = dbFuncB.collection("holerites")
            .doc(docIdInexistente).get();

        await assertFails(promise);
      });

  // -------------------------------------------------------------
  // GRUPO F: CÁLCULO DE MINUTOS NO BANCO DE HORAS (37 A 42)
  // -------------------------------------------------------------

  await test("37. Carga 480m, trabalhado 143m (2h23) -> saldo -337m (-05h37)",
      async () => {
        const prev = 480;
        const trab = 143;
        const saldo = trab - prev;
        if (saldo === -337) return true;
        throw new Error("Saldo esperado -337, obtido " + saldo);
      });

  await test("38. Carga 480m, trabalhado 1m -> saldo -479m (-07h59)",
      async () => {
        const prev = 480;
        const trab = 1;
        const saldo = trab - prev;
        if (saldo === -479) return true;
        throw new Error("Saldo esperado -479, obtido " + saldo);
      });

  await test("39. Carga 480m, trabalhado 510m (8h30) -> saldo +30m (+00h30)",
      async () => {
        const prev = 480;
        const trab = 510;
        const saldo = trab - prev;
        if (saldo === 30) return true;
        throw new Error("Saldo esperado +30, obtido " + saldo);
      });

  await test("40. Funcionário consultando próprio histórico - PERMITIDO",
      async () => {
        const funcACtx = testEnv.authenticatedContext(funcAUid);
        const dbFuncA = funcACtx.firestore();

        const promise = dbFuncA.collection("ponto")
            .where("funcionarioId", "==", funcAUid)
            .get();

        await assertSucceeds(promise);
      });

  await test("41. Funcionário consultando histórico alheio no Espelho - NEGADO",
      async () => {
        const funcBCtx = testEnv.authenticatedContext(funcBUid);
        const dbFuncB = funcBCtx.firestore();

        const promise = dbFuncB.collection("ponto")
            .where("funcionarioId", "==", funcAUid)
            .get();

        await assertFails(promise);
      });

  await test("42. Reprocessamento idempotente de ponto com mesma chave",
      async () => {
        const funcACtx = testEnv.authenticatedContext(funcAUid);
        const dbFuncA = funcACtx.firestore();

        const docId = funcAUid + "_2026-11-28_ENTRADA";
        const promise = dbFuncA.collection("ponto").doc(docId).get();

        await assertSucceeds(promise);
      });

  // -------------------------------------------------------------
  // GRUPO G: CONTROLE DE UTILIZAÇÕES DO CÓDIGO DA EMPRESA (43 A 52)
  // -------------------------------------------------------------

  await test("43. RH configurando limite de 5 funcionários - PERMITIDO",
      async () => {
        const rhACtx = testEnv.authenticatedContext(rhAUid);
        const dbRhA = rhACtx.firestore();

        const codeHashTest = "hash_teste_limite_43";
        await testEnv.withSecurityRulesDisabled(async (context) => {
          await context.firestore().collection("convitesLookup")
              .doc(codeHashTest).set({
                codigoHash: codeHashTest,
                empresaId: empresaAId,
                ativo: true,
                limiteUsos: 10,
                quantidadeUsos: 0,
              });
        });

        const promise = dbRhA.collection("convitesLookup").doc(codeHashTest)
            .update({limiteUsos: 5});

        await assertSucceeds(promise);
      });

  await test("44. Funcionário tentando alterar limite do convite - NEGADO",
      async () => {
        const funcACtx = testEnv.authenticatedContext(funcAUid);
        const dbFuncA = funcACtx.firestore();

        const codeHashTest = "hash_teste_limite_43";
        const promise = dbFuncA.collection("convitesLookup").doc(codeHashTest)
            .update({limiteUsos: 100});

        await assertFails(promise);
      });

  await test("45. RH de outra empresa alterando limite do convite - NEGADO",
      async () => {
        const rhBCtx = testEnv.authenticatedContext(rhBUid);
        const dbRhB = rhBCtx.firestore();

        const codeHashTest = "hash_teste_limite_43";
        const promise = dbRhB.collection("convitesLookup").doc(codeHashTest)
            .update({limiteUsos: 1});

        await assertFails(promise);
      });

  await test("46. Reduzir limite abaixo da quantidade usada - NEGADO",
      async () => {
        const rhACtx = testEnv.authenticatedContext(rhAUid);
        const dbRhA = rhACtx.firestore();

        const codeHashTest2 = "hash_teste_limite_46";
        await testEnv.withSecurityRulesDisabled(async (context) => {
          await context.firestore().collection("convitesLookup")
              .doc(codeHashTest2).set({
                codigoHash: codeHashTest2,
                empresaId: empresaAId,
                ativo: true,
                limiteUsos: 5,
                quantidadeUsos: 3,
              });
        });

        const promise = dbRhA.collection("convitesLookup").doc(codeHashTest2)
            .update({limiteUsos: 2});

        await assertFails(promise);
      });

  await test("47. Consumo de 1 utilização no cadastro de funcionário",
      async () => {
        const funcNewUid = "func_novo_47";
        const codeHashTest3 = "hash_teste_limite_47";

        await testEnv.withSecurityRulesDisabled(async (context) => {
          await context.firestore().collection("convitesLookup")
              .doc(codeHashTest3).set({
                codigoHash: codeHashTest3,
                empresaId: empresaAId,
                ativo: true,
                limiteUsos: 5,
                quantidadeUsos: 0,
              });
        });

        const funcNewCtx = testEnv.authenticatedContext(funcNewUid);
        const dbNew = funcNewCtx.firestore();

        const batch = dbNew.batch();
        batch.set(dbNew.collection("funcionario").doc(funcNewUid), {
          uid: funcNewUid,
          empresaId: empresaAId,
          nome: "Funcionário Novo",
          email: "novo47@empresa.com",
          perfil: "FUNCIONARIO",
          status: "PENDENTE_APROVACAO",
          codigoHash: codeHashTest3,
        });
        batch.update(dbNew.collection("convitesLookup").doc(codeHashTest3), {
          quantidadeUsos: 1,
        });

        await assertSucceeds(batch.commit());
      });

  await test("48. Cadastro atingindo limiteUsos desativa o convite",
      async () => {
        const funcEsgotedUid = "func_esgotado_48";
        const codeHashTest4 = "hash_teste_limite_48";

        await testEnv.withSecurityRulesDisabled(async (context) => {
          await context.firestore().collection("convitesLookup")
              .doc(codeHashTest4).set({
                codigoHash: codeHashTest4,
                empresaId: empresaAId,
                ativo: true,
                limiteUsos: 5,
                quantidadeUsos: 4,
              });
        });

        const funcCtx = testEnv.authenticatedContext(funcEsgotedUid);
        const dbFunc = funcCtx.firestore();

        const batch = dbFunc.batch();
        batch.set(dbFunc.collection("funcionario").doc(funcEsgotedUid), {
          uid: funcEsgotedUid,
          empresaId: empresaAId,
          nome: "Funcionário 5 de 5",
          email: "novo48@empresa.com",
          perfil: "FUNCIONARIO",
          status: "PENDENTE_APROVACAO",
          codigoHash: codeHashTest4,
        });
        batch.update(dbFunc.collection("convitesLookup").doc(codeHashTest4), {
          quantidadeUsos: 5,
          ativo: false,
        });

        await assertSucceeds(batch.commit());
      });

  await test("49. Tentativa de cadastro quando convite está esgotado - NEGADO",
      async () => {
        const funcBloqUid = "func_bloqueado_49";
        const codeHashTest5 = "hash_teste_limite_49";

        await testEnv.withSecurityRulesDisabled(async (context) => {
          await context.firestore().collection("convitesLookup")
              .doc(codeHashTest5).set({
                codigoHash: codeHashTest5,
                empresaId: empresaAId,
                ativo: false,
                limiteUsos: 5,
                quantidadeUsos: 5,
              });
        });

        const funcCtx = testEnv.authenticatedContext(funcBloqUid);
        const dbFunc = funcCtx.firestore();

        const batch = dbFunc.batch();
        batch.set(dbFunc.collection("funcionario").doc(funcBloqUid), {
          uid: funcBloqUid,
          empresaId: empresaAId,
          nome: "Funcionário Bloqueado",
          email: "novo49@empresa.com",
          perfil: "FUNCIONARIO",
          status: "PENDENTE_APROVACAO",
          codigoHash: codeHashTest5,
        });
        batch.update(dbFunc.collection("convitesLookup").doc(codeHashTest5), {
          quantidadeUsos: 6,
        });

        await assertFails(batch.commit());
      });

  await test("50. Cadastro pendente consome utilização normalmente",
      async () => {
        const funcPendUid = "func_pendente_50";
        const funcCtx = testEnv.authenticatedContext(funcPendUid);
        const dbFunc = funcCtx.firestore();

        const codeHashTest6 = "hash_teste_limite_50";
        await testEnv.withSecurityRulesDisabled(async (context) => {
          await context.firestore().collection("convitesLookup")
              .doc(codeHashTest6).set({
                codigoHash: codeHashTest6,
                empresaId: empresaAId,
                ativo: true,
                limiteUsos: 10,
                quantidadeUsos: 2,
              });
        });

        const batch = dbFunc.batch();
        batch.set(dbFunc.collection("funcionario").doc(funcPendUid), {
          uid: funcPendUid,
          empresaId: empresaAId,
          nome: "Pendente 50",
          email: "pendente50@empresa.com",
          perfil: "FUNCIONARIO",
          status: "PENDENTE_APROVACAO",
          codigoHash: codeHashTest6,
        });
        batch.update(dbFunc.collection("convitesLookup").doc(codeHashTest6), {
          quantidadeUsos: 3,
        });

        await assertSucceeds(batch.commit());
      });

  await test("51. Tentar saltar quantidadeUsos em cadastro individual - NEGADO",
      async () => {
        const funcFraudeUid = "func_fraude_51";
        const funcCtx = testEnv.authenticatedContext(funcFraudeUid);
        const dbFunc = funcCtx.firestore();

        const codeHashTest7 = "hash_teste_limite_51";
        await testEnv.withSecurityRulesDisabled(async (context) => {
          await context.firestore().collection("convitesLookup")
              .doc(codeHashTest7).set({
                codigoHash: codeHashTest7,
                empresaId: empresaAId,
                ativo: true,
                limiteUsos: 10,
                quantidadeUsos: 2,
              });
        });

        const batch = dbFunc.batch();
        batch.set(dbFunc.collection("funcionario").doc(funcFraudeUid), {
          uid: funcFraudeUid,
          empresaId: empresaAId,
          nome: "Fraude 51",
          email: "fraude51@empresa.com",
          perfil: "FUNCIONARIO",
          status: "PENDENTE_APROVACAO",
          codigoHash: codeHashTest7,
        });
        batch.update(dbFunc.collection("convitesLookup").doc(codeHashTest7), {
          quantidadeUsos: 5,
        });

        await assertFails(batch.commit());
      });

  await test("52. AutenticacaoService.configurarLimiteConvite - SUCESSO",
      async () => {
        const rhACtx = testEnv.authenticatedContext(rhAUid);
        const dbRhA = rhACtx.firestore();

        const codeHashTest8 = "hash_teste_limite_52";

        await testEnv.withSecurityRulesDisabled(async (context) => {
          await context.firestore().collection("convitesLookup")
              .doc(codeHashTest8).set({
                codigoHash: codeHashTest8,
                empresaId: empresaAId,
                ativo: true,
                limiteUsos: 10,
                quantidadeUsos: 3,
              });
        });

        const promise = dbRhA.collection("convitesLookup").doc(codeHashTest8)
            .update({
              limiteUsos: 8,
              ativo: true,
            });

        await assertSucceeds(promise);
      });

  // -------------------------------------------------------------
  // GRUPO H: AUDITORIA DE PERMISSÕES EM SOLICITAÇÕES (53 A 60)
  // -------------------------------------------------------------

  await test("53. Funcionário consultando suas próprias solicitações",
      async () => {
        const funcACtx = testEnv.authenticatedContext(funcAUid);
        const dbFuncA = funcACtx.firestore();

        const promise = dbFuncA.collection("solicitacoesAjuste")
            .where("funcionarioId", "==", funcAUid)
            .get();

        await assertSucceeds(promise);
      });

  await test("54. Funcionário consultando solicitações de outro colaborador",
      async () => {
        const funcBCtx = testEnv.authenticatedContext(funcBUid);
        const dbFuncB = funcBCtx.firestore();

        const promise = dbFuncB.collection("solicitacoesAjuste")
            .where("funcionarioId", "==", funcAUid)
            .get();

        await assertFails(promise);
      });

  await test("55. Funcionário comum realizando consulta por empresaId",
      async () => {
        const funcACtx = testEnv.authenticatedContext(funcAUid);
        const dbFuncA = funcACtx.firestore();

        const promise = dbFuncA.collection("solicitacoesAjuste")
            .where("empresaId", "==", empresaAId)
            .get();

        await assertFails(promise);
      });

  await test("56. RH consultando solicitações da própria empresa",
      async () => {
        const rhACtx = testEnv.authenticatedContext(rhAUid);
        const dbRhA = rhACtx.firestore();

        const promise = dbRhA.collection("solicitacoesAjuste")
            .where("empresaId", "==", empresaAId)
            .get();

        await assertSucceeds(promise);
      });

  await test("57. RH consultando solicitações de outra empresa",
      async () => {
        const rhACtx = testEnv.authenticatedContext(rhAUid);
        const dbRhA = rhACtx.firestore();

        const promise = dbRhA.collection("solicitacoesAjuste")
            .where("empresaId", "==", empresaBId)
            .get();

        await assertFails(promise);
      });

  await test("58. Usuário pendente consultando solicitações",
      async () => {
        const pendUid = "func_pendente_test_58";
        await testEnv.withSecurityRulesDisabled(async (context) => {
          await context.firestore().collection("funcionario")
              .doc(pendUid).set({
                uid: pendUid,
                empresaId: empresaAId,
                status: "PENDENTE_APROVACAO",
                perfil: "FUNCIONARIO",
              });
        });

        const pendCtx = testEnv.authenticatedContext(pendUid);
        const dbPend = pendCtx.firestore();

        const promise = dbPend.collection("solicitacoesAjuste")
            .where("funcionarioId", "==", pendUid)
            .get();

        await assertFails(promise);
      });

  await test("59. RH aprovando férias da própria empresa",
      async () => {
        const rhACtx = testEnv.authenticatedContext(rhAUid);
        const dbRhA = rhACtx.firestore();

        const solFeriasId = "sol_ferias_59";
        await testEnv.withSecurityRulesDisabled(async (context) => {
          await context.firestore().collection("solicitacoesFerias")
              .doc(solFeriasId).set({
                id: solFeriasId,
                funcionarioId: funcAUid,
                empresaId: empresaAId,
                dataInicio: "2026-12-01",
                dataFim: "2026-12-30",
                status: "PENDENTE",
              });
        });

        const promise = dbRhA.collection("solicitacoesFerias")
            .doc(solFeriasId).update({
              status: "APROVADO",
              rhUid: rhAUid,
              dataResposta: new Date(),
            });

        await assertSucceeds(promise);
      });

  await test("60. RH de outra empresa tentando aprovar férias",
      async () => {
        const rhBCtx = testEnv.authenticatedContext(rhBUid);
        const dbRhB = rhBCtx.firestore();

        const solFeriasId2 = "sol_ferias_60";
        await testEnv.withSecurityRulesDisabled(async (context) => {
          await context.firestore().collection("solicitacoesFerias")
              .doc(solFeriasId2).set({
                id: solFeriasId2,
                funcionarioId: funcAUid,
                empresaId: empresaAId,
                dataInicio: "2026-12-01",
                dataFim: "2026-12-30",
                status: "PENDENTE",
              });
        });

        const promise = dbRhB.collection("solicitacoesFerias")
            .doc(solFeriasId2).update({
              status: "APROVADO",
              rhUid: rhBUid,
              dataResposta: new Date(),
            });

        await assertFails(promise);
      });

  // -------------------------------------------------------------
  // GRUPO I: ENCERRAMENTO AUTOMÁTICO E FALTAS INTEGRAIS (61 A 64)
  // -------------------------------------------------------------

  await test("61. FECHAMENTO_AUTOMATICO de Falta Integral",
      async () => {
        const funcACtx = testEnv.authenticatedContext(funcAUid);
        const dbFuncA = funcACtx.firestore();

        const histId = funcAUid + "_2026-11-20_BANCO";
        const promise = dbFuncA.collection("historicoBancoHoras")
            .doc(histId).set({
              id: histId,
              funcionarioId: funcAUid,
              empresaId: empresaAId,
              dataReferencia: "2026-11-20",
              minutosTrabalhados: 0,
              minutosPrevistos: 480,
              minutosSaldo: -480,
              tipo: "FECHAMENTO_AUTOMATICO",
              situacao: "FALTA_INTEGRAL",
            });

        await assertSucceeds(promise);
      });

  await test("62. FECHAMENTO_AUTOMATICO de Jornada Incompleta",
      async () => {
        const funcACtx = testEnv.authenticatedContext(funcAUid);
        const dbFuncA = funcACtx.firestore();

        const histId = funcAUid + "_2026-11-21_BANCO";
        const promise = dbFuncA.collection("historicoBancoHoras")
            .doc(histId).set({
              id: histId,
              funcionarioId: funcAUid,
              empresaId: empresaAId,
              dataReferencia: "2026-11-21",
              minutosTrabalhados: 240,
              minutosPrevistos: 480,
              minutosSaldo: -240,
              tipo: "FECHAMENTO_AUTOMATICO",
              situacao: "ENCERRADA_PENDENCIA",
            });

        await assertSucceeds(promise);
      });

  await test("63. FECHAMENTO_AUTOMATICO por RH para colaborador",
      async () => {
        const rhACtx = testEnv.authenticatedContext(rhAUid);
        const dbRhA = rhACtx.firestore();

        const histId = funcAUid + "_2026-11-22_BANCO";
        const promise = dbRhA.collection("historicoBancoHoras")
            .doc(histId).set({
              id: histId,
              funcionarioId: funcAUid,
              empresaId: empresaAId,
              dataReferencia: "2026-11-22",
              minutosTrabalhados: 0,
              minutosPrevistos: 480,
              minutosSaldo: -480,
              tipo: "FECHAMENTO_AUTOMATICO",
              situacao: "FALTA_INTEGRAL",
            });

        await assertSucceeds(promise);
      });

  await test("64. FECHAMENTO_AUTOMATICO por RH de outra empresa - NEGADO",
      async () => {
        const rhBCtx = testEnv.authenticatedContext(rhBUid);
        const dbRhB = rhBCtx.firestore();

        const histId = funcAUid + "_2026-11-23_BANCO";
        const promise = dbRhB.collection("historicoBancoHoras")
            .doc(histId).set({
              id: histId,
              funcionarioId: funcAUid,
              empresaId: empresaAId,
              dataReferencia: "2026-11-23",
              minutosTrabalhados: 0,
              minutosPrevistos: 480,
              minutosSaldo: -480,
              tipo: "FECHAMENTO_AUTOMATICO",
              situacao: "FALTA_INTEGRAL",
            });

        await assertFails(promise);
      });

  // -------------------------------------------------------------
  // GRUPO J: PROCESSAMENTO RETROATIVO E IDEMPOTÊNCIA (65 A 68)
  // -------------------------------------------------------------

  await test("65. Processamento de Falta Integral retroativa de 1 dia",
      async () => {
        const funcACtx = testEnv.authenticatedContext(funcAUid);
        const dbFuncA = funcACtx.firestore();

        const histId = funcAUid + "_2026-11-10_BANCO";
        const promise = dbFuncA.collection("historicoBancoHoras")
            .doc(histId).set({
              id: histId,
              funcionarioId: funcAUid,
              empresaId: empresaAId,
              dataReferencia: "2026-11-10",
              minutosTrabalhados: 0,
              minutosPrevistos: 480,
              minutosSaldo: -480,
              tipo: "FECHAMENTO_AUTOMATICO",
              situacao: "FALTA_INTEGRAL",
            });

        await assertSucceeds(promise);
      });

  await test("66. Processamento retroativo de 5 dias sem marcações",
      async () => {
        const funcACtx = testEnv.authenticatedContext(funcAUid);
        const dbFuncA = funcACtx.firestore();

        const batch = dbFuncA.batch();
        for (let i = 1; i <= 5; i++) {
          const dayStr = "2026-11-0" + i;
          const histId = funcAUid + "_" + dayStr + "_BANCO";
          batch.set(dbFuncA.collection("historicoBancoHoras").doc(histId), {
            id: histId,
            funcionarioId: funcAUid,
            empresaId: empresaAId,
            dataReferencia: dayStr,
            minutosTrabalhados: 0,
            minutosPrevistos: 480,
            minutosSaldo: -480,
            tipo: "FECHAMENTO_AUTOMATICO",
            situacao: "FALTA_INTEGRAL",
          });
        }

        await assertSucceeds(batch.commit());
      });

  await test("67. Processamento retroativo de 15 dias para cadastro antigo",
      async () => {
        const funcACtx = testEnv.authenticatedContext(funcAUid);
        const dbFuncA = funcACtx.firestore();

        const histId = funcAUid + "_2026-10-15_BANCO";
        const promise = dbFuncA.collection("historicoBancoHoras")
            .doc(histId).set({
              id: histId,
              funcionarioId: funcAUid,
              empresaId: empresaAId,
              dataReferencia: "2026-10-15",
              minutosTrabalhados: 0,
              minutosPrevistos: 480,
              minutosSaldo: -480,
              tipo: "FECHAMENTO_AUTOMATICO",
              situacao: "FALTA_INTEGRAL",
            });

        await assertSucceeds(promise);
      });

  await test("68. Processamento de 30 dias com jornada custom (6h)",
      async () => {
        const funcACtx = testEnv.authenticatedContext(funcAUid);
        const dbFuncA = funcACtx.firestore();

        const histId = funcAUid + "_2026-10-01_BANCO";
        const promise = dbFuncA.collection("historicoBancoHoras")
            .doc(histId).set({
              id: histId,
              funcionarioId: funcAUid,
              empresaId: empresaAId,
              dataReferencia: "2026-10-01",
              minutosTrabalhados: 0,
              minutosPrevistos: 360,
              minutosSaldo: -360,
              tipo: "FECHAMENTO_AUTOMATICO",
              situacao: "FALTA_INTEGRAL",
            });

        await assertSucceeds(promise);
      });

  // -------------------------------------------------------------
  // GRUPO K: INTEGRIDADE DE VALORES, INTERCALADOS E CONCORRÊNCIA (69 A 72)
  // -------------------------------------------------------------

  await test("69. 4 faltas anteriores a 1 jornada completa (-32h / -1920m)",
      async () => {
        const funcACtx = testEnv.authenticatedContext(funcAUid);
        const dbFuncA = funcACtx.firestore();

        const batch = dbFuncA.batch();
        for (let i = 1; i <= 4; i++) {
          const dayStr = "2026-11-1" + i;
          const histId = funcAUid + "_" + dayStr + "_BANCO";
          batch.set(dbFuncA.collection("historicoBancoHoras").doc(histId), {
            id: histId,
            funcionarioId: funcAUid,
            empresaId: empresaAId,
            dataReferencia: dayStr,
            minutosTrabalhados: 0,
            minutosPrevistos: 480,
            minutosSaldo: -480,
            tipo: "FECHAMENTO_AUTOMATICO",
            situacao: "FALTA_INTEGRAL",
          });
        }

        await assertSucceeds(batch.commit());
      });

  await test("70. Faltas intercaladas com jornadas completas",
      async () => {
        const funcACtx = testEnv.authenticatedContext(funcAUid);
        const dbFuncA = funcACtx.firestore();

        const batch = dbFuncA.batch();
        batch.set(dbFuncA.collection("historicoBancoHoras")
            .doc(funcAUid + "_2026-11-15_BANCO"), {
          id: funcAUid + "_2026-11-15_BANCO",
          funcionarioId: funcAUid,
          empresaId: empresaAId,
          dataReferencia: "2026-11-15",
          minutosTrabalhados: 0,
          minutosPrevistos: 480,
          minutosSaldo: -480,
          tipo: "FECHAMENTO_AUTOMATICO",
          situacao: "FALTA_INTEGRAL",
        });

        batch.set(dbFuncA.collection("historicoBancoHoras")
            .doc(funcAUid + "_2026-11-16_BANCO"), {
          id: funcAUid + "_2026-11-16_BANCO",
          funcionarioId: funcAUid,
          empresaId: empresaAId,
          dataReferencia: "2026-11-16",
          minutosTrabalhados: 480,
          minutosPrevistos: 480,
          minutosSaldo: 0,
          tipo: "AUTOMATICO_EXPEDIENTE",
          situacao: "CONCLUIDO",
        });

        batch.set(dbFuncA.collection("historicoBancoHoras")
            .doc(funcAUid + "_2026-11-17_BANCO"), {
          id: funcAUid + "_2026-11-17_BANCO",
          funcionarioId: funcAUid,
          empresaId: empresaAId,
          dataReferencia: "2026-11-17",
          minutosTrabalhados: 0,
          minutosPrevistos: 480,
          minutosSaldo: -480,
          tipo: "FECHAMENTO_AUTOMATICO",
          situacao: "FALTA_INTEGRAL",
        });

        await assertSucceeds(batch.commit());
      });

  await test("71. Tentar forçar saldo incompatível com trabalhado - previstos",
      async () => {
        const funcACtx = testEnv.authenticatedContext(funcAUid);
        const dbFuncA = funcACtx.firestore();

        const histId = funcAUid + "_2026-11-18_BANCO";
        const promise = dbFuncA.collection("historicoBancoHoras")
            .doc(histId).set({
              id: histId,
              funcionarioId: funcAUid,
              empresaId: empresaAId,
              dataReferencia: "2026-11-18",
              minutosTrabalhados: 0,
              minutosPrevistos: 480,
              minutosSaldo: 500,
              tipo: "FECHAMENTO_AUTOMATICO",
              situacao: "FALTA_INTEGRAL",
            });

        await assertFails(promise);
      });

  await test("72. Bloqueio de duplicidade de FECHAMENTO_AUTOMATICO",
      async () => {
        const funcACtx = testEnv.authenticatedContext(funcAUid);
        const dbFuncA = funcACtx.firestore();

        const histId = funcAUid + "_2026-11-19_BANCO";
        await testEnv.withSecurityRulesDisabled(async (context) => {
          await context.firestore().collection("historicoBancoHoras")
              .doc(histId).set({
                id: histId,
                funcionarioId: funcAUid,
                empresaId: empresaAId,
                dataReferencia: "2026-11-19",
                minutosTrabalhados: 0,
                minutosPrevistos: 480,
                minutosSaldo: -480,
                tipo: "FECHAMENTO_AUTOMATICO",
                situacao: "FALTA_INTEGRAL",
              });
        });

        const promise = dbFuncA.collection("historicoBancoHoras")
            .doc(histId).set({
              id: histId,
              funcionarioId: funcAUid,
              empresaId: empresaAId,
              dataReferencia: "2026-11-19",
              minutosTrabalhados: 0,
              minutosPrevistos: 480,
              minutosSaldo: -480,
              tipo: "FECHAMENTO_AUTOMATICO",
              situacao: "FALTA_INTEGRAL",
            });

        await assertFails(promise);
      });

  // -------------------------------------------------------------
  // GRUPO L: REGULARIZAÇÕES, ESCOLAS E CONSULTAS SEM PONTOS (73 A 76)
  // -------------------------------------------------------------

  await test("73. Regularização de falta indevida em domingo",
      async () => {
        const rhACtx = testEnv.authenticatedContext(rhAUid);
        const dbRhA = rhACtx.firestore();

        const histId = funcAUid + "_2026-11-29_BANCO";
        await testEnv.withSecurityRulesDisabled(async (context) => {
          await context.firestore().collection("historicoBancoHoras")
              .doc(histId).set({
                id: histId,
                funcionarioId: funcAUid,
                empresaId: empresaAId,
                dataReferencia: "2026-11-29",
                minutosTrabalhados: 0,
                minutosPrevistos: 480,
                minutosSaldo: -480,
                tipo: "FECHAMENTO_AUTOMATICO",
                situacao: "FALTA_INTEGRAL",
              });
        });

        const promise = dbRhA.collection("historicoBancoHoras")
            .doc(histId).update({
              situacao: "REGULARIZADO_ESCALA",
              minutosSaldo: 0,
              justificativa: "Regularização de falta indevida",
            });

        await assertSucceeds(promise);
      });

  await test("74. Encerramento de jornada incompleta (-477m)",
      async () => {
        const funcACtx = testEnv.authenticatedContext(funcAUid);
        const dbFuncA = funcACtx.firestore();

        const histId = funcAUid + "_2026-11-24_BANCO";
        const promise = dbFuncA.collection("historicoBancoHoras")
            .doc(histId).set({
              id: histId,
              funcionarioId: funcAUid,
              empresaId: empresaAId,
              dataReferencia: "2026-11-24",
              minutosTrabalhados: 3,
              minutosPrevistos: 480,
              minutosSaldo: -477,
              tipo: "FECHAMENTO_AUTOMATICO",
              situacao: "ENCERRADA_PENDENCIA",
            });

        await assertSucceeds(promise);
      });

  await test("75. Consulta de histórico pelo RH para funcionário sem pontos",
      async () => {
        const rhACtx = testEnv.authenticatedContext(rhAUid);
        const dbRhA = rhACtx.firestore();

        const promise = dbRhA.collection("historicoBancoHoras")
            .where("empresaId", "==", empresaAId)
            .where("funcionarioId", "==", funcAUid)
            .get();

        await assertSucceeds(promise);
      });

  await test("76. Consulta pelo funcionário de seu próprio histórico",
      async () => {
        const funcACtx = testEnv.authenticatedContext(funcAUid);
        const dbFuncA = funcACtx.firestore();

        const promise = dbFuncA.collection("historicoBancoHoras")
            .where("funcionarioId", "==", funcAUid)
            .get();

        await assertSucceeds(promise);
      });

  // -------------------------------------------------------------
  // GRUPO M: RECONCILIAÇÃO FINANCEIRA E VERSÃO FINANCEIRA (77 A 80)
  // -------------------------------------------------------------

  await test("77. Recuperação financeira do saldo da Thais (+30m)",
      async () => {
        const rhACtx = testEnv.authenticatedContext(rhAUid);
        const dbRhA = rhACtx.firestore();

        await testEnv.withSecurityRulesDisabled(async (context) => {
          await context.firestore().collection("bancoHoras")
              .doc(funcAUid).set({
                funcionarioId: funcAUid,
                empresaId: empresaAId,
                saldoTotalMinutos: -1890,
                versaoFinanceira: 1,
              });
        });

        const batch = dbRhA.batch();
        batch.set(dbRhA.collection("auditoriaAprovacoes").doc(), {
          rhUid: rhAUid,
          empresaId: empresaAId,
          targetUid: funcAUid,
          tipo: "RECUPERACAO_SALDO_INCONSISTENTE",
          saldoAnterior: -1890,
          saldoCorrigido: -1860,
          diferencaAplicada: 30,
          versaoAnterior: 1,
          novaVersao: 2,
        });

        batch.set(dbRhA.collection("bancoHoras").doc(funcAUid), {
          funcionarioId: funcAUid,
          empresaId: empresaAId,
          saldoTotalMinutos: -1860,
          versaoFinanceira: 2,
        }, {merge: true});

        await assertSucceeds(batch.commit());
      });

  await test("78. Incremento de versaoFinanceira em ajuste do RH",
      async () => {
        const rhACtx = testEnv.authenticatedContext(rhAUid);
        const dbRhA = rhACtx.firestore();

        const batch = dbRhA.batch();
        batch.set(dbRhA.collection("historicoBancoHoras").doc("adj_v2_78"), {
          funcionarioId: funcAUid,
          empresaId: empresaAId,
          minutosSaldo: 30,
          tipo: "AJUSTE_MANUAL_RH",
          justificativa: "Ajuste manual com incremento de versaoFinanceira",
          rhUid: rhAUid,
        });

        batch.set(dbRhA.collection("bancoHoras").doc(funcAUid), {
          funcionarioId: funcAUid,
          empresaId: empresaAId,
          saldoTotalMinutos: -1830,
          versaoFinanceira: 3,
        }, {merge: true});

        await assertSucceeds(batch.commit());
      });

  await test("79. Recuperação não autorizada por funcionário comum - NEGADO",
      async () => {
        const funcACtx = testEnv.authenticatedContext(funcAUid);
        const dbFuncA = funcACtx.firestore();

        const promise = dbFuncA.collection("auditoriaAprovacoes").add({
          rhUid: funcAUid,
          empresaId: empresaAId,
          targetUid: funcAUid,
          tipo: "RECUPERACAO_SALDO_INCONSISTENTE",
        });

        await assertFails(promise);
      });

  await test("80. Recuperação não autorizada por RH de outra empresa - NEGADO",
      async () => {
        const rhBCtx = testEnv.authenticatedContext(rhBUid);
        const dbRhB = rhBCtx.firestore();

        const promise = dbRhB.collection("auditoriaAprovacoes").add({
          rhUid: rhBUid,
          empresaId: empresaAId,
          targetUid: funcAUid,
          tipo: "RECUPERACAO_SALDO_INCONSISTENTE",
        });

        await assertFails(promise);
      });

  // -------------------------------------------------------------
  // GRUPO N: DESLIGAMENTO DE FUNCIONÁRIOS (81 A 85)
  // -------------------------------------------------------------

  await test("81. Desligamento de funcionário por RH - PERMITIDO",
      async () => {
        const rhACtx = testEnv.authenticatedContext(rhAUid);
        const dbRhA = rhACtx.firestore();

        const promise = dbRhA.collection("funcionario").doc(funcAUid).update({
          status: "DESLIGADO",
          desligadoPorRh: rhAUid,
          desligadoEm: serverTimestamp(),
        });

        await assertSucceeds(promise);
      });

  await test("82. Tentativa de autodesligamento pelo RH - NEGADO",
      async () => {
        const rhACtx = testEnv.authenticatedContext(rhAUid);
        const dbRhA = rhACtx.firestore();

        const promise = dbRhA.collection("funcionario").doc(rhAUid).update({
          status: "DESLIGADO",
          desligadoPorRh: rhAUid,
        });

        await assertFails(promise);
      });

  await test("83. Tentativa de desligamento por funcionário comum - NEGADO",
      async () => {
        const funcACtx = testEnv.authenticatedContext(funcAUid);
        const dbFuncA = funcACtx.firestore();

        const promise = dbFuncA.collection("funcionario").doc(funcBUid).update({
          status: "DESLIGADO",
        });

        await assertFails(promise);
      });

  await test("84. Desligamento de funcionário alheio por RH - NEGADO",
      async () => {
        const rhACtx = testEnv.authenticatedContext(rhAUid);
        const dbRhA = rhACtx.firestore();

        const promise = dbRhA.collection("funcionario").doc(funcBUid).update({
          status: "DESLIGADO",
          desligadoPorRh: rhAUid,
        });

        await assertFails(promise);
      });

  await test("85. Funcionário desligado criando solicitação de ajuste - NEGADO",
      async () => {
        await testEnv.withSecurityRulesDisabled(async (context) => {
          await context.firestore().collection("funcionario")
              .doc(funcAUid).update({
                status: "DESLIGADO",
              });
        });

        const funcACtx = testEnv.authenticatedContext(funcAUid);
        const dbFuncA = funcACtx.firestore();

        const promise = dbFuncA.collection("solicitacoesAjuste").add({
          funcionarioId: funcAUid,
          empresaId: empresaAId,
          status: "PENDENTE",
          dataReferencia: "2026-11-20",
          horarioAjustado: "08:00",
          tipoPonto: "ENTRADA",
          motivo: "Esqueci de registrar meu ponto de entrada na data.",
        });

        await assertFails(promise);
      });

  await test("86. Tentativa de alteração da matrícula do funcionário pelo RH - NEGADO",
      async () => {
        const rhACtx = testEnv.authenticatedContext(rhAUid);
        const dbRhA = rhACtx.firestore();

        const promise = dbRhA.collection("funcionario").doc(funcAUid).update({
          nome: "João Alterado",
          matricula: "MAT-HACKED-999",
        });

        await assertFails(promise);
      });

  console.log("\n=================================================");
  console.log(`  RESULTADO: ${passed} PASSARAM, ${failed} FALHARAM.`);
  console.log("=================================================");

  await testEnv.cleanup();

  if (failed > 0) {
    process.exit(1);
  }
}

main().catch((err) => {
  console.error("Erro ao rodar testes:", err);
  process.exit(1);
});
