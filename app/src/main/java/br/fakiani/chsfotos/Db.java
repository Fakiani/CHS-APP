package br.fakiani.chsfotos;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.net.Uri;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Banco local com o vínculo foto ↔ ambiente. As fotos em si ficam na galeria (Imagens/CHS Fotos). */
final class Db extends SQLiteOpenHelper {

    static final class Foto {
        long id;
        String andar;
        int ambId;
        String ambNome;
        float x, y;
        Uri uri;
        String arquivo, data, hora, origem;
        long ts;
    }

    static final class Dia {
        String data;
        int fotos, ambientes;
    }

    private static Db inst;

    static synchronized Db get(Context c) {
        if (inst == null) inst = new Db(c.getApplicationContext());
        return inst;
    }

    private Db(Context c) { super(c, "fotos.db", null, 2); }

    @Override public void onCreate(SQLiteDatabase d) {
        d.execSQL("CREATE TABLE fotos(id INTEGER PRIMARY KEY AUTOINCREMENT, andar TEXT, amb_id INTEGER, amb_nome TEXT,"
                + " x REAL, y REAL, uri TEXT, arquivo TEXT, data TEXT, hora TEXT, ts INTEGER, origem TEXT)");
        d.execSQL("CREATE INDEX ix_data ON fotos(andar, data)");
        d.execSQL("CREATE INDEX ix_amb ON fotos(andar, amb_id)");
        Medicao.criarTabelas(d);
    }

    @Override public void onUpgrade(SQLiteDatabase d, int a, int b) {
        if (a < 2) Medicao.criarTabelas(d);
    }

    @Override public void onConfigure(SQLiteDatabase d) { d.setForeignKeyConstraintsEnabled(true); }

    static String data(long ts) { return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(ts)); }
    static String hora(long ts) { return new SimpleDateFormat("HH:mm", Locale.US).format(new Date(ts)); }
    static String hoje() { return data(System.currentTimeMillis()); }

    long inserir(Foto f) {
        ContentValues v = new ContentValues();
        v.put("andar", f.andar);
        v.put("amb_id", f.ambId);
        v.put("amb_nome", f.ambNome);
        v.put("x", f.x);
        v.put("y", f.y);
        v.put("uri", f.uri.toString());
        v.put("arquivo", f.arquivo);
        v.put("data", data(f.ts));
        v.put("hora", hora(f.ts));
        v.put("ts", f.ts);
        v.put("origem", f.origem);
        f.id = getWritableDatabase().insert("fotos", null, v);
        return f.id;
    }

    void mover(long id, int ambId, String nome) {
        ContentValues v = new ContentValues();
        v.put("amb_id", ambId);
        v.put("amb_nome", nome);
        getWritableDatabase().update("fotos", v, "id=?", new String[]{"" + id});
    }

    void excluir(long id) { getWritableDatabase().delete("fotos", "id=?", new String[]{"" + id}); }

    List<Foto> fotos(String where, String[] args, String ordem) {
        List<Foto> l = new ArrayList<>();
        try (Cursor c = getReadableDatabase().query("fotos", null, where, args, null, null, ordem)) {
            while (c.moveToNext()) {
                Foto f = new Foto();
                f.id = c.getLong(c.getColumnIndexOrThrow("id"));
                f.andar = c.getString(c.getColumnIndexOrThrow("andar"));
                f.ambId = c.getInt(c.getColumnIndexOrThrow("amb_id"));
                f.ambNome = c.getString(c.getColumnIndexOrThrow("amb_nome"));
                f.x = c.getFloat(c.getColumnIndexOrThrow("x"));
                f.y = c.getFloat(c.getColumnIndexOrThrow("y"));
                f.uri = Uri.parse(c.getString(c.getColumnIndexOrThrow("uri")));
                f.arquivo = c.getString(c.getColumnIndexOrThrow("arquivo"));
                f.data = c.getString(c.getColumnIndexOrThrow("data"));
                f.hora = c.getString(c.getColumnIndexOrThrow("hora"));
                f.ts = c.getLong(c.getColumnIndexOrThrow("ts"));
                f.origem = c.getString(c.getColumnIndexOrThrow("origem"));
                l.add(f);
            }
        }
        return l;
    }

    Foto porId(long id) {
        List<Foto> l = fotos("id=?", new String[]{"" + id}, null);
        return l.isEmpty() ? null : l.get(0);
    }

    List<Foto> doDia(String andar, String data) {
        return fotos("andar=? AND data=?", new String[]{andar, data}, "amb_nome COLLATE NOCASE, ts");
    }

    List<Foto> doAmbiente(String andar, int ambId) {
        return fotos("andar=? AND amb_id=?", new String[]{andar, "" + ambId}, "ts DESC");
    }

    List<Foto> doAmbienteNoDia(String andar, int ambId, String data) {
        return fotos("andar=? AND amb_id=? AND data=?", new String[]{andar, "" + ambId, data}, "ts");
    }

    List<Foto> doAndar(String andar) { return fotos("andar=?", new String[]{andar}, "ts"); }

    List<Dia> dias(String andar) {
        List<Dia> l = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT data, COUNT(*), COUNT(DISTINCT amb_id) FROM fotos WHERE andar=? GROUP BY data ORDER BY data DESC",
                new String[]{andar})) {
            while (c.moveToNext()) {
                Dia d = new Dia();
                d.data = c.getString(0);
                d.fotos = c.getInt(1);
                d.ambientes = c.getInt(2);
                l.add(d);
            }
        }
        return l;
    }

    Set<Integer> ambientesComFotos(String andar) {
        Set<Integer> s = new HashSet<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT DISTINCT amb_id FROM fotos WHERE andar=?", new String[]{andar})) {
            while (c.moveToNext()) s.add(c.getInt(0));
        }
        return s;
    }

    int contar(String andar, int ambId) {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM fotos WHERE andar=? AND amb_id=?",
                new String[]{andar, "" + ambId})) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }
}
