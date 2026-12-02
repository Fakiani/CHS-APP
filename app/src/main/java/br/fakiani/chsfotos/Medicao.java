package br.fakiani.chsfotos;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Itens da medição, vínculo item × ambiente (com quantidade) e lançamentos de % com histórico. */
final class Medicao {

    static final class Item {
        long id;
        String andar, codigo = "", descricao = "", unidade = "", fase = "", origem = "manual";
        Double preco;
        int ordem;

        String titulo() { return (codigo == null || codigo.isEmpty() ? "" : codigo + " – ") + descricao; }
        @Override public String toString() { return titulo(); }
    }

    /** Um item num ambiente, com o % mais recente (ou até uma data de corte). */
    static final class ItemAmb {
        long id, itemId;
        int ambId;
        String ambNome;
        Double qtd;
        float pct;          // % medido (0–100)
        boolean liberada;   // retenção liberada no último lançamento
        String ultData, ultObs;
        Item item;
    }

    static final class Lanc {
        long id, itemAmbId, ts;
        String data, obs;
        float pct;
        boolean liberacao;
    }

    static void criarTabelas(SQLiteDatabase d) {
        d.execSQL("CREATE TABLE IF NOT EXISTS itens(id INTEGER PRIMARY KEY AUTOINCREMENT, andar TEXT, codigo TEXT, descricao TEXT,"
                + " unidade TEXT, preco REAL, fase TEXT, ordem INTEGER, origem TEXT)");
        d.execSQL("CREATE TABLE IF NOT EXISTS item_amb(id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + " item_id INTEGER NOT NULL REFERENCES itens(id) ON DELETE CASCADE, amb_id INTEGER, amb_nome TEXT, qtd REAL,"
                + " UNIQUE(item_id, amb_id))");
        d.execSQL("CREATE TABLE IF NOT EXISTS lanc(id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + " item_amb_id INTEGER NOT NULL REFERENCES item_amb(id) ON DELETE CASCADE, ts INTEGER, data TEXT, pct REAL,"
                + " liberacao INTEGER, obs TEXT)");
        d.execSQL("CREATE INDEX IF NOT EXISTS ix_lanc ON lanc(item_amb_id, data, ts)");
    }

    // ---------- configuração ----------
    static float retencao(Context c) {
        return c.getSharedPreferences("chs", Context.MODE_PRIVATE).getFloat("retencao", 5f);
    }

    static void definirRetencao(Context c, float r) {
        c.getSharedPreferences("chs", Context.MODE_PRIVATE).edit().putFloat("retencao", r).apply();
    }

    /** Máximo da barra: 100% menos a retenção. */
    static int maximo(Context c) { return Math.round(100f - retencao(c)); }

    private static SQLiteDatabase w(Context c) { return Db.get(c).getWritableDatabase(); }
    private static SQLiteDatabase r(Context c) { return Db.get(c).getReadableDatabase(); }

    // ---------- itens ----------
    static List<Item> itens(Context c, String andar) {
        List<Item> l = new ArrayList<>();
        try (Cursor cur = r(c).query("itens", null, "andar=?", new String[]{andar}, null, null, "ordem, codigo COLLATE NOCASE, id")) {
            while (cur.moveToNext()) l.add(lerItem(cur));
        }
        return l;
    }

    static Item item(Context c, long id) {
        try (Cursor cur = r(c).query("itens", null, "id=?", new String[]{"" + id}, null, null, null)) {
            return cur.moveToFirst() ? lerItem(cur) : null;
        }
    }

    private static Item lerItem(Cursor cur) {
        Item i = new Item();
        i.id = cur.getLong(cur.getColumnIndexOrThrow("id"));
        i.andar = cur.getString(cur.getColumnIndexOrThrow("andar"));
        i.codigo = nz(cur.getString(cur.getColumnIndexOrThrow("codigo")));
        i.descricao = nz(cur.getString(cur.getColumnIndexOrThrow("descricao")));
        i.unidade = nz(cur.getString(cur.getColumnIndexOrThrow("unidade")));
        int ip = cur.getColumnIndexOrThrow("preco");
        i.preco = cur.isNull(ip) ? null : cur.getDouble(ip);
        i.fase = nz(cur.getString(cur.getColumnIndexOrThrow("fase")));
        i.ordem = cur.getInt(cur.getColumnIndexOrThrow("ordem"));
        i.origem = nz(cur.getString(cur.getColumnIndexOrThrow("origem")));
        return i;
    }

    static long salvarItem(Context c, Item i) {
        ContentValues v = new ContentValues();
        v.put("andar", i.andar);
        v.put("codigo", i.codigo);
        v.put("descricao", i.descricao);
        v.put("unidade", i.unidade);
        if (i.preco == null) v.putNull("preco"); else v.put("preco", i.preco);
        v.put("fase", i.fase);
        v.put("ordem", i.ordem);
        v.put("origem", i.origem);
        if (i.id > 0) w(c).update("itens", v, "id=?", new String[]{"" + i.id});
        else i.id = w(c).insert("itens", null, v);
        return i.id;
    }

    static void excluirItem(Context c, long id) { w(c).delete("itens", "id=?", new String[]{"" + id}); }

    // ---------- vínculo item × ambiente ----------
    static void vincular(Context c, long itemId, int ambId, String ambNome, Double qtd) {
        ContentValues v = new ContentValues();
        v.put("item_id", itemId);
        v.put("amb_id", ambId);
        v.put("amb_nome", ambNome);
        if (qtd == null) v.putNull("qtd"); else v.put("qtd", qtd);
        if (w(c).update("item_amb", v, "item_id=? AND amb_id=?", new String[]{"" + itemId, "" + ambId}) == 0)
            w(c).insert("item_amb", null, v);
    }

    static void definirQtd(Context c, long itemAmbId, Double qtd) {
        ContentValues v = new ContentValues();
        if (qtd == null) v.putNull("qtd"); else v.put("qtd", qtd);
        w(c).update("item_amb", v, "id=?", new String[]{"" + itemAmbId});
    }

    static void desvincular(Context c, long itemAmbId) { w(c).delete("item_amb", "id=?", new String[]{"" + itemAmbId}); }

    /** Vínculos com o % na data de corte (yyyy-MM-dd, inclusive). corte == null: o mais recente. */
    private static List<ItemAmb> vinculos(Context c, String where, String[] args, String corte) {
        String cond = corte == null ? "" : " AND l.data<=?";
        String sub = "(SELECT %s FROM lanc l WHERE l.item_amb_id=ia.id" + cond + " ORDER BY l.data DESC, l.ts DESC, l.id DESC LIMIT 1)";
        String sql = "SELECT ia.id, ia.item_id, ia.amb_id, ia.amb_nome, ia.qtd, "
                + String.format(sub, "pct") + ", " + String.format(sub, "liberacao") + ", "
                + String.format(sub, "data") + ", " + String.format(sub, "obs")
                + " FROM item_amb ia JOIN itens i ON i.id=ia.item_id WHERE " + where
                + " ORDER BY i.ordem, i.codigo COLLATE NOCASE, i.id, ia.amb_nome COLLATE NOCASE";
        List<String> a = new ArrayList<>();
        if (corte != null) for (int k = 0; k < 4; k++) a.add(corte);
        for (String s : args) a.add(s);
        List<ItemAmb> l = new ArrayList<>();
        Map<Long, Item> cache = new HashMap<>();
        try (Cursor cur = r(c).rawQuery(sql, a.toArray(new String[0]))) {
            while (cur.moveToNext()) {
                ItemAmb x = new ItemAmb();
                x.id = cur.getLong(0);
                x.itemId = cur.getLong(1);
                x.ambId = cur.getInt(2);
                x.ambNome = cur.getString(3);
                x.qtd = cur.isNull(4) ? null : cur.getDouble(4);
                x.pct = cur.isNull(5) ? 0f : cur.getFloat(5);
                x.liberada = !cur.isNull(6) && cur.getInt(6) == 1;
                x.ultData = cur.isNull(7) ? null : cur.getString(7);
                x.ultObs = cur.isNull(8) ? null : cur.getString(8);
                Item it = cache.get(x.itemId);
                if (it == null) { it = item(c, x.itemId); cache.put(x.itemId, it); }
                x.item = it;
                l.add(x);
            }
        }
        return l;
    }

    static List<ItemAmb> doAmbiente(Context c, String andar, int ambId) {
        return vinculos(c, "i.andar=? AND ia.amb_id=?", new String[]{andar, "" + ambId}, null);
    }

    static List<ItemAmb> doItem(Context c, long itemId) {
        return vinculos(c, "ia.item_id=?", new String[]{"" + itemId}, null);
    }

    static List<ItemAmb> doAndar(Context c, String andar, String corte) {
        return vinculos(c, "i.andar=?", new String[]{andar}, corte);
    }

    // ---------- lançamentos ----------
    static void lancar(Context c, long itemAmbId, long ts, float pct, boolean liberacao, String obs) {
        ContentValues v = new ContentValues();
        v.put("item_amb_id", itemAmbId);
        v.put("ts", ts);
        v.put("data", Db.data(ts));
        v.put("pct", pct);
        v.put("liberacao", liberacao ? 1 : 0);
        if (obs == null || obs.trim().isEmpty()) v.putNull("obs"); else v.put("obs", obs.trim());
        w(c).insert("lanc", null, v);
    }

    static void excluirLanc(Context c, long id) { w(c).delete("lanc", "id=?", new String[]{"" + id}); }

    static List<Lanc> historico(Context c, long itemAmbId) {
        return lancs(c, "item_amb_id=?", new String[]{"" + itemAmbId});
    }

    private static List<Lanc> lancs(Context c, String where, String[] args) {
        List<Lanc> l = new ArrayList<>();
        try (Cursor cur = r(c).query("lanc", null, where, args, null, null, "data DESC, ts DESC, id DESC")) {
            while (cur.moveToNext()) {
                Lanc x = new Lanc();
                x.id = cur.getLong(cur.getColumnIndexOrThrow("id"));
                x.itemAmbId = cur.getLong(cur.getColumnIndexOrThrow("item_amb_id"));
                x.ts = cur.getLong(cur.getColumnIndexOrThrow("ts"));
                x.data = cur.getString(cur.getColumnIndexOrThrow("data"));
                x.pct = cur.getFloat(cur.getColumnIndexOrThrow("pct"));
                x.liberacao = cur.getInt(cur.getColumnIndexOrThrow("liberacao")) == 1;
                int io = cur.getColumnIndexOrThrow("obs");
                x.obs = cur.isNull(io) ? null : cur.getString(io);
                l.add(x);
            }
        }
        return l;
    }

    /** Lançamentos do andar entre duas datas (inclusive), do mais antigo ao mais recente. */
    static List<Lanc> lancsPeriodo(Context c, String andar, String ini, String fim) {
        List<Lanc> l = lancs(c, "data>=? AND data<=? AND item_amb_id IN (SELECT ia.id FROM item_amb ia JOIN itens i ON i.id=ia.item_id WHERE i.andar=?)",
                new String[]{ini, fim, andar});
        java.util.Collections.reverse(l);
        return l;
    }

    static String primeiraData(Context c, String andar) {
        try (Cursor cur = r(c).rawQuery("SELECT MIN(l.data) FROM lanc l JOIN item_amb ia ON ia.id=l.item_amb_id JOIN itens i ON i.id=ia.item_id WHERE i.andar=?",
                new String[]{andar})) {
            return cur.moveToFirst() && !cur.isNull(0) ? cur.getString(0) : null;
        }
    }

    // ---------- cálculos ----------
    /** % de um conjunto de vínculos ponderado pela quantidade; sem quantidade, peso igual. */
    static float ponderado(List<ItemAmb> l) {
        if (l.isEmpty()) return 0f;
        double sq = 0, sp = 0;
        boolean todos = true;
        for (ItemAmb x : l) if (x.qtd == null || x.qtd <= 0) { todos = false; break; }
        for (ItemAmb x : l) {
            double peso = todos ? x.qtd : 1;
            sq += peso;
            sp += peso * x.pct;
        }
        return sq == 0 ? 0f : (float) (sp / sq);
    }

    /** % geral de um ambiente: ponderado pelo valor (qtd × preço) quando todos os itens têm os dois; senão, média simples. */
    static float geral(List<ItemAmb> l) {
        if (l.isEmpty()) return 0f;
        boolean valor = true;
        for (ItemAmb x : l)
            if (x.qtd == null || x.qtd <= 0 || x.item == null || x.item.preco == null || x.item.preco <= 0) { valor = false; break; }
        double s = 0, sp = 0;
        for (ItemAmb x : l) {
            double peso = valor ? x.qtd * x.item.preco : 1;
            s += peso;
            sp += peso * x.pct;
        }
        return s == 0 ? 0f : (float) (sp / s);
    }

    /** % por ambiente para colorir a planta. itemId == null: avanço geral do ambiente. */
    static Map<Integer, Float> porAmbiente(Context c, String andar, Long itemId) {
        Map<Integer, List<ItemAmb>> g = new HashMap<>();
        for (ItemAmb x : doAndar(c, andar, null)) {
            if (itemId != null && x.itemId != itemId) continue;
            g.computeIfAbsent(x.ambId, k -> new ArrayList<>()).add(x);
        }
        Map<Integer, Float> r = new HashMap<>();
        for (Map.Entry<Integer, List<ItemAmb>> e : g.entrySet()) r.put(e.getKey(), geral(e.getValue()));
        return r;
    }

    static String fmtPct(float p) {
        if (Math.abs(p - Math.round(p)) < 0.05f) return Math.round(p) + "%";
        return String.format(java.util.Locale.US, "%.1f%%", p).replace('.', ',');
    }

    static String fmtNum(Double v) {
        if (v == null) return "";
        if (Math.abs(v - Math.round(v)) < 1e-9) return String.valueOf(Math.round(v));
        return String.format(java.util.Locale.US, "%.2f", v).replace('.', ',');
    }

    static Double lerNum(String s) {
        if (s == null) return null;
        s = s.trim().replace(" ", "");
        if (s.isEmpty()) return null;
        if (s.contains(",")) s = s.replace(".", "").replace(',', '.');
        try { return Double.parseDouble(s); } catch (NumberFormatException e) { return null; }
    }

    private static String nz(String s) { return s == null ? "" : s; }
}
