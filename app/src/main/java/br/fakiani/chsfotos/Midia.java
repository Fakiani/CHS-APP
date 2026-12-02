package br.fakiani.chsfotos;

import android.content.ClipData;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Environment;
import android.os.ParcelFileDescriptor;
import android.provider.MediaStore;

import java.io.InputStream;
import java.io.OutputStream;
import java.text.Normalizer;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Arquivos de foto na galeria (Imagens/CHS Fotos), importação, compartilhamento e ZIP. */
final class Midia {

    static final String PASTA_FOTOS = Environment.DIRECTORY_PICTURES + "/CHS Fotos";
    static final String PASTA_ZIP = Environment.DIRECTORY_DOWNLOADS + "/CHS Fotos";

    static String nomeArquivo(String andar, String ambiente, long ts) {
        String d = new SimpleDateFormat("yyyy-MM-dd_HHmmss", Locale.US).format(new Date(ts));
        return "CHS_" + andar + "_" + d + "_" + slug(ambiente) + ".jpg";
    }

    static String slug(String s) {
        String n = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        n = n.replaceAll("[^A-Za-z0-9]+", "-").replaceAll("^-+|-+$", "");
        return n.length() > 60 ? n.substring(0, 60) : n;
    }

    static String pastaSegura(String s) { return s.replaceAll("[\\\\/:*?\"<>|]", "-").trim(); }

    private static Uri colecaoImagens() { return MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY); }

    /** Cria o arquivo vazio que a câmera vai preencher. */
    static Uri criarParaCamera(Context c, String nome, long ts) {
        ContentValues v = new ContentValues();
        v.put(MediaStore.MediaColumns.DISPLAY_NAME, nome);
        v.put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg");
        v.put(MediaStore.MediaColumns.RELATIVE_PATH, PASTA_FOTOS);
        v.put(MediaStore.MediaColumns.DATE_TAKEN, ts);
        return c.getContentResolver().insert(colecaoImagens(), v);
    }

    static long tamanho(Context c, Uri u) {
        try (ParcelFileDescriptor pfd = c.getContentResolver().openFileDescriptor(u, "r")) {
            return pfd == null ? 0 : pfd.getStatSize();
        } catch (Exception e) {
            return 0;
        }
    }

    static void apagar(Context c, Uri u) {
        try { c.getContentResolver().delete(u, null, null); } catch (Exception ignored) { }
    }

    /** Copia uma foto escolhida na galeria para Imagens/CHS Fotos, com nome padronizado. */
    static Uri importar(Context c, Uri origem, String nome, long ts) throws Exception {
        ContentResolver r = c.getContentResolver();
        ContentValues v = new ContentValues();
        v.put(MediaStore.MediaColumns.DISPLAY_NAME, nome);
        v.put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg");
        v.put(MediaStore.MediaColumns.RELATIVE_PATH, PASTA_FOTOS);
        v.put(MediaStore.MediaColumns.DATE_TAKEN, ts);
        v.put(MediaStore.MediaColumns.IS_PENDING, 1);
        Uri u = r.insert(colecaoImagens(), v);
        if (u == null) throw new Exception("não foi possível criar o arquivo");
        try (InputStream in = r.openInputStream(origem); OutputStream out = r.openOutputStream(u)) {
            if (in == null || out == null) throw new Exception("não foi possível ler a foto");
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        } catch (Exception e) {
            apagar(c, u);
            throw e;
        }
        ContentValues f = new ContentValues();
        f.put(MediaStore.MediaColumns.IS_PENDING, 0);
        r.update(u, f, null, null);
        return u;
    }

    /** Data em que a foto foi tirada (EXIF ou galeria); se não houver, agora. */
    static long dataDaFoto(Context c, Uri u) {
        try (InputStream in = c.getContentResolver().openInputStream(u)) {
            if (in != null) {
                ExifInterface e = new ExifInterface(in);
                String s = e.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL);
                if (s == null) s = e.getAttribute(ExifInterface.TAG_DATETIME);
                if (s != null) {
                    Date d = new SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).parse(s.trim());
                    if (d != null) return d.getTime();
                }
            }
        } catch (Exception ignored) { }
        try (Cursor cur = c.getContentResolver().query(u, new String[]{MediaStore.MediaColumns.DATE_TAKEN}, null, null, null)) {
            if (cur != null && cur.moveToFirst() && !cur.isNull(0) && cur.getLong(0) > 0) return cur.getLong(0);
        } catch (Exception ignored) { }
        return System.currentTimeMillis();
    }

    static Intent compartilhar(List<Uri> uris, String texto, String tipo) {
        Intent i;
        if (uris.size() == 1) {
            i = new Intent(Intent.ACTION_SEND);
            i.putExtra(Intent.EXTRA_STREAM, uris.get(0));
        } else {
            i = new Intent(Intent.ACTION_SEND_MULTIPLE);
            i.putParcelableArrayListExtra(Intent.EXTRA_STREAM, new ArrayList<>(uris));
        }
        i.setType(tipo);
        if (texto != null) i.putExtra(Intent.EXTRA_TEXT, texto);
        ClipData cd = ClipData.newRawUri("", uris.get(0));
        for (int k = 1; k < uris.size(); k++) cd.addItem(new ClipData.Item(uris.get(k)));
        i.setClipData(cd);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        return Intent.createChooser(i, "Compartilhar");
    }

    static Intent compartilharFotos(List<Db.Foto> fotos, String texto) {
        List<Uri> l = new ArrayList<>();
        for (Db.Foto f : fotos) l.add(f.uri);
        return compartilhar(l, texto, "image/jpeg");
    }

    /** ZIP com uma pasta por ambiente, salvo em Downloads/CHS Fotos. */
    static Uri zip(Context c, String nomeZip, List<Db.Foto> fotos) throws Exception {
        ContentResolver r = c.getContentResolver();
        ContentValues v = new ContentValues();
        v.put(MediaStore.MediaColumns.DISPLAY_NAME, nomeZip);
        v.put(MediaStore.MediaColumns.MIME_TYPE, "application/zip");
        v.put(MediaStore.MediaColumns.RELATIVE_PATH, PASTA_ZIP);
        v.put(MediaStore.MediaColumns.IS_PENDING, 1);
        Uri u = r.insert(MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), v);
        if (u == null) throw new Exception("não foi possível criar o ZIP");
        Set<String> usados = new HashSet<>();
        try (OutputStream os = r.openOutputStream(u); ZipOutputStream z = new ZipOutputStream(os)) {
            byte[] buf = new byte[65536];
            for (Db.Foto f : fotos) {
                String nome = pastaSegura(f.ambNome) + "/" + (f.arquivo != null ? f.arquivo : f.id + ".jpg");
                String base = nome;
                int k = 2;
                while (!usados.add(nome)) nome = base.replace(".jpg", "_" + (k++) + ".jpg");
                try (InputStream in = r.openInputStream(f.uri)) {
                    if (in == null) continue;
                    z.putNextEntry(new ZipEntry(nome));
                    int n;
                    while ((n = in.read(buf)) > 0) z.write(buf, 0, n);
                    z.closeEntry();
                } catch (Exception ignored) { }
            }
        } catch (Exception e) {
            apagar(c, u);
            throw e;
        }
        ContentValues f = new ContentValues();
        f.put(MediaStore.MediaColumns.IS_PENDING, 0);
        r.update(u, f, null, null);
        return u;
    }
}
