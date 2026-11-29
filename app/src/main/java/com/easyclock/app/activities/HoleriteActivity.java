package com.easyclock.app.activities;

import android.os.Bundle;
import android.util.Log;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.easyclock.app.R;
import com.easyclock.app.adapters.HoleriteAdapter;
import com.easyclock.app.dao.HoleriteDAO;
import com.easyclock.app.model.AnexoItem;
import com.easyclock.app.model.Holerite;
import com.easyclock.app.service.AnexoHelper;
import com.easyclock.app.service.AutenticacaoService;
import com.google.android.material.appbar.MaterialToolbar;

public class HoleriteActivity extends AppCompatActivity {

    private static final String TAG = "HoleriteActivity";

    private RecyclerView rvHistoricoHolerites;

    private AutenticacaoService autenticacaoService;
    private HoleriteDAO holeriteDAO;
    private HoleriteAdapter holeriteAdapter;

    private String uidFuncionario;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_holerite);

        autenticacaoService = new AutenticacaoService();
        holeriteDAO = new HoleriteDAO();

        inicializarComponentes();
        carregarHoleritesDoFuncionario();
    }

    private void inicializarComponentes() {
        MaterialToolbar toolbarHolerite = findViewById(R.id.toolbarHolerite);
        if (toolbarHolerite != null) {
            toolbarHolerite.setNavigationOnClickListener(v -> finish());
            toolbarHolerite.setTitle("Meus Holerites");
        }

        rvHistoricoHolerites = findViewById(R.id.rvHistoricoHolerites);

        holeriteAdapter = new HoleriteAdapter(holerite -> {
            if (holerite == null) return;

            AnexoItem item = new AnexoItem(
                    holerite.getId(),
                    holerite.getNomeArquivo() != null ? holerite.getNomeArquivo() : "holerite.pdf",
                    holerite.getMimeType() != null ? holerite.getMimeType() : "application/pdf",
                    holerite.getTamanhoBytes(),
                    holerite.getUriLocal()
            );
            item.setCaminhoStorage(holerite.getCaminhoStorage());
            item.setDownloadUrl(holerite.getDownloadUrl());
            item.setConteudoBase64(holerite.getConteudoBase64());

            AnexoHelper.abrirAnexo(HoleriteActivity.this, item);
        });

        if (rvHistoricoHolerites != null) {
            rvHistoricoHolerites.setLayoutManager(new LinearLayoutManager(this));
            rvHistoricoHolerites.setAdapter(holeriteAdapter);
        }
    }

    private void carregarHoleritesDoFuncionario() {
        uidFuncionario = autenticacaoService.getUidAtual();
        if (uidFuncionario == null) {
            Toast.makeText(this, "Usuário não autenticado.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        holeriteDAO.listarPorFuncionario(uidFuncionario)
                .addOnSuccessListener(lista -> {
                    if (holeriteAdapter != null) {
                        holeriteAdapter.setLista(lista);
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Erro ao carregar holerites do funcionário", e);
                    Toast.makeText(this, "Erro ao carregar holerites: " + e.getLocalizedMessage(), Toast.LENGTH_SHORT).show();
                });
    }
}
