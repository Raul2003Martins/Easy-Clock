package com.easyclock.app.service;

import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.util.Base64;
import android.util.Log;
import android.webkit.MimeTypeMap;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import com.easyclock.app.model.AnexoItem;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public class AnexoHelper {

    private static final String TAG = "AnexoHelper";
    public static final long LIMITE_TAMANHO_BYTES = 10 * 1024 * 1024; // 10 MB individual
    public static final long LIMITE_BASE64_BYTES = 500 * 1024; // 500 KB individual
    public static final long LIMITE_AGREGADO_FIRESTORE_BYTES = 600 * 1024; // 600 KB limite agregado total para documento Firestore
    public static final int LIMITE_QUANTIDADE = 5;

    public static AnexoItem obterInfoAnexo(Context context, Uri uri) {
        if (context == null || uri == null) return null;

        String nome = "anexo_" + System.currentTimeMillis();
        String mimeType = context.getContentResolver().getType(uri);
        long tamanho = 0;

        try {
            if ("content".equalsIgnoreCase(uri.getScheme())) {
                try (Cursor cursor = context.getContentResolver().query(uri, null, null, null, null)) {
                    if (cursor != null && cursor.moveToFirst()) {
                        int nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                        int sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE);

                        if (nameIndex != -1) {
                            String displayName = cursor.getString(nameIndex);
                            if (displayName != null && !displayName.trim().isEmpty()) {
                                nome = displayName;
                            }
                        }
                        if (sizeIndex != -1) {
                            tamanho = cursor.getLong(sizeIndex);
                        }
                    }
                }
            } else if ("file".equalsIgnoreCase(uri.getScheme()) && uri.getPath() != null) {
                File f = new File(uri.getPath());
                nome = f.getName();
                tamanho = f.length();
            }

            if (mimeType == null || mimeType.trim().isEmpty()) {
                String fileExtension = MimeTypeMap.getFileExtensionFromUrl(uri.toString());
                if (fileExtension != null) {
                    mimeType = MimeTypeMap.getSingleton().getMimeTypeFromExtension(fileExtension.toLowerCase(Locale.US));
                }
            }
            if (mimeType == null) {
                if (nome.toLowerCase().endsWith(".pdf")) mimeType = "application/pdf";
                else if (nome.toLowerCase().endsWith(".jpg") || nome.toLowerCase().endsWith(".jpeg")) mimeType = "image/jpeg";
                else if (nome.toLowerCase().endsWith(".png")) mimeType = "image/png";
                else mimeType = "application/octet-stream";
            }

            if (tamanho == 0) {
                try (InputStream is = context.getContentResolver().openInputStream(uri)) {
                    if (is != null) {
                        tamanho = is.available();
                    }
                }
            }

            String id = UUID.randomUUID().toString();
            return new AnexoItem(id, nome, mimeType, tamanho, uri.toString());
        } catch (Exception e) {
            Log.e(TAG, "Erro ao obter informações do anexo para " + uri, e);
            return null;
        }
    }

    public static String formatarTamanho(long bytes) {
        if (bytes <= 0) return "0 B";
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format(Locale.getDefault(), "%.1f KB", bytes / 1024.0f);
        return String.format(Locale.getDefault(), "%.1f MB", bytes / (1024.0f * 1024.0f));
    }

    public static Task<List<AnexoItem>> processarEEnviarAnexos(
            Context context,
            String empresaId,
            String uid,
            String tipoSolicitacao,
            String solicitacaoId,
            List<AnexoItem> anexosLocais) {

        if (context == null || anexosLocais == null || anexosLocais.isEmpty()) {
            return Tasks.forResult(new ArrayList<>());
        }

        List<AnexoItem> resultado = new ArrayList<>();
        long tamanhoAgregadoBase64 = 0;

        for (AnexoItem anexo : anexosLocais) {
            try {
                if (anexo.getUriLocal() != null && anexo.getConteudoBase64() == null) {
                    Uri uri = Uri.parse(anexo.getUriLocal());
                    try (InputStream inputStream = context.getContentResolver().openInputStream(uri)) {
                        if (inputStream != null) {
                            ByteArrayOutputStream baos = new ByteArrayOutputStream();
                            byte[] buffer = new byte[8192];
                            int bytesRead;
                            while ((bytesRead = inputStream.read(buffer)) != -1) {
                                baos.write(buffer, 0, bytesRead);
                            }
                            byte[] bytes = baos.toByteArray();
                            long base64SizeEst = (long) (bytes.length * 1.35);

                            // Valida limite individual E limite agregado acumulado para não estourar 1 MiB do documento Firestore
                            if (bytes.length <= LIMITE_BASE64_BYTES && (tamanhoAgregadoBase64 + base64SizeEst) <= LIMITE_AGREGADO_FIRESTORE_BYTES) {
                                String base64Str = Base64.encodeToString(bytes, Base64.NO_WRAP);
                                anexo.setConteudoBase64(base64Str);
                                tamanhoAgregadoBase64 += base64Str.length();
                            }
                        }
                    }
                }
                String path = String.format("solicitacoes/%s/%s/%s/%s_%s",
                        empresaId != null ? empresaId : "geral",
                        uid != null ? uid : "anon",
                        solicitacaoId,
                        anexo.getId(),
                        anexo.getNomeExibicao());
                anexo.setCaminhoStorage(path);
                resultado.add(anexo);
            } catch (Exception e) {
                Log.w(TAG, "Falha ao processar anexo " + anexo.getNomeExibicao() + ": " + e.getLocalizedMessage());
                resultado.add(anexo);
            }
        }

        return Tasks.forResult(resultado);
    }

    public static void abrirAnexo(Context context, AnexoItem anexo) {
        if (context == null || anexo == null) return;

        try {
            // 1. Tenta abrir a partir do payload Base64 (garante funcionamento em qualquer dispositivo)
            if (anexo.getConteudoBase64() != null && !anexo.getConteudoBase64().trim().isEmpty()) {
                try {
                    byte[] bytes = Base64.decode(anexo.getConteudoBase64(), Base64.DEFAULT);
                    File tempDir = new File(context.getCacheDir(), "anexos");
                    if (!tempDir.exists()) {
                        boolean created = tempDir.mkdirs();
                        if (!created) Log.w(TAG, "Diretório temporário de anexos existente ou não criado.");
                    }

                    File tempFile = new File(tempDir, anexo.getNomeExibicao() != null ? anexo.getNomeExibicao() : "anexo.dat");
                    try (FileOutputStream fos = new FileOutputStream(tempFile)) {
                        fos.write(bytes);
                    }

                    Uri contentUri = FileProvider.getUriForFile(context, context.getPackageName() + ".fileprovider", tempFile);
                    Intent intent = new Intent(Intent.ACTION_VIEW);
                    intent.setDataAndType(contentUri, anexo.getMimeType() != null ? anexo.getMimeType() : "*/*");
                    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                    context.startActivity(intent);
                    return;
                } catch (Exception e) {
                    Log.e(TAG, "Falha ao abrir anexo a partir de Base64: " + e.getLocalizedMessage(), e);
                }
            }

            // 2. Tenta abrir a partir da URL pública de download do Cloud Storage
            if (anexo.getDownloadUrl() != null && !anexo.getDownloadUrl().trim().isEmpty()) {
                Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(anexo.getDownloadUrl()));
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(intent);
                return;
            }

            // 3. Tenta abrir pela URI local (somente se estiver no mesmo dispositivo onde foi selecionado)
            if (anexo.getUriLocal() != null && !anexo.getUriLocal().trim().isEmpty()) {
                try {
                    Uri uri = Uri.parse(anexo.getUriLocal());
                    Intent intent = new Intent(Intent.ACTION_VIEW);
                    intent.setDataAndType(uri, anexo.getMimeType() != null ? anexo.getMimeType() : "*/*");
                    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                    context.startActivity(intent);
                    return;
                } catch (SecurityException se) {
                    Log.w(TAG, "Permissão negada para URI local de outro dispositivo: " + se.getLocalizedMessage());
                    Toast.makeText(context, "Este anexo pertence a outro dispositivo e necessita do Cloud Storage ativo para visualização remota.", Toast.LENGTH_LONG).show();
                    return;
                }
            }

            Toast.makeText(context, "Anexo indisponível para visualização.", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Log.e(TAG, "Erro ao abrir anexo " + anexo.getNomeExibicao(), e);
            Toast.makeText(context, "Não foi possível abrir o anexo: " + e.getLocalizedMessage(), Toast.LENGTH_SHORT).show();
        }
    }
}
