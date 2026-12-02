package br.fakiani.chsfotos;

import android.content.Context;
import android.graphics.Path;
import android.graphics.RectF;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

/** Planta de um trecho de um pavimento (ex.: 1º andar › Retaguarda): blocos de imagem (tiles) e
 *  ambientes com seus polígonos. O id (pasta em assets/plantas) é a chave gravada nas fotos e na
 *  medição; nome e pavimento são só para exibição.
 *  Todas as coordenadas são em pontos do PDF, relativas ao canto da área recortada. */
final class Planta {

    static final class Nivel {
        int n;
        float escala;      // pixels do bloco por ponto da planta
        int nx, ny;
        final HashSet<String> blocos = new HashSet<>();
    }

    static final class Ambiente {
        int id;
        String nome;
        float x, y;        // posição do nome
        final List<float[]> poligonos = new ArrayList<>();
        final Path path = new Path();
        final RectF limites = new RectF();

        boolean contem(float px, float py) {
            if (!limites.contains(px, py)) return false;
            for (float[] p : poligonos) if (dentro(p, px, py)) return true;
            return false;
        }

        float distancia(float px, float py) {
            float best = Float.MAX_VALUE;
            for (float[] p : poligonos) {
                int n = p.length / 2;
                for (int i = 0, j = n - 1; i < n; j = i++) {
                    best = Math.min(best, distSeg(px, py, p[2 * j], p[2 * j + 1], p[2 * i], p[2 * i + 1]));
                }
            }
            return best;
        }

        @Override public String toString() { return nome; }
    }

    /** Resumo de uma planta para o seletor Pavimento › Nome. */
    static final class Info {
        String id, nome, pavimento;
        int ordem;
        @Override public String toString() { return nome; }
    }

    String id, nome, pavimento, unidade;
    int ordem;
    float largura, altura;
    int tile;
    final List<Nivel> niveis = new ArrayList<>();      // do mais detalhado (0) ao mais leve
    final List<Ambiente> ambientes = new ArrayList<>();
    final Map<Integer, Ambiente> porId = new HashMap<>();

    static List<String> andares(Context c) {
        List<String> r = new ArrayList<>();
        try {
            String[] l = c.getAssets().list("plantas");
            if (l != null) for (String s : l) r.add(s);
        } catch (IOException ignored) { }
        Collections.sort(r);
        return r;
    }

    /** Todas as plantas, em ordem de pavimento (campo "ordem") e depois de nome. */
    static List<Info> listar(Context c) {
        List<Info> r = new ArrayList<>();
        for (String id : andares(c)) {
            try {
                JSONObject j = new JSONObject(ler(c, "plantas/" + id + "/planta.json"));
                Info i = new Info();
                i.id = id;
                i.nome = j.optString("nome", id);
                i.pavimento = j.optString("pavimento", "");
                i.ordem = j.optInt("ordem", 99);
                r.add(i);
            } catch (Exception ignored) { }
        }
        r.sort((a, b) -> a.ordem != b.ordem ? Integer.compare(a.ordem, b.ordem) : a.nome.compareToIgnoreCase(b.nome));
        return r;
    }

    /** Pavimentos na ordem de exibição, cada um com suas plantas. */
    static java.util.LinkedHashMap<String, List<Info>> porPavimento(Context c) {
        java.util.LinkedHashMap<String, List<Info>> m = new java.util.LinkedHashMap<>();
        for (Info i : listar(c)) {
            List<Info> l = m.get(i.pavimento);
            if (l == null) { l = new ArrayList<>(); m.put(i.pavimento, l); }
            l.add(i);
        }
        return m;
    }

    /** "1º andar › Retaguarda" (ou só o nome, se a planta não tiver pavimento). */
    String titulo() { return pavimento == null || pavimento.isEmpty() ? nome : pavimento + " › " + nome; }

    static Planta carregar(Context c, String id) throws Exception {
        Planta p = new Planta();
        String base = "plantas/" + id + "/";
        JSONObject j = new JSONObject(ler(c, base + "planta.json"));
        p.id = j.getString("id");
        p.nome = j.getString("nome");
        p.pavimento = j.optString("pavimento", "");
        p.ordem = j.optInt("ordem", 99);
        p.unidade = j.optString("unidade", "");
        p.largura = (float) j.getDouble("largura");
        p.altura = (float) j.getDouble("altura");
        p.tile = j.getInt("tile");
        JSONArray origem = j.getJSONArray("origem");
        float ox = (float) origem.getDouble(0), oy = (float) origem.getDouble(1);
        JSONArray nv = j.getJSONArray("niveis");
        for (int i = 0; i < nv.length(); i++) {
            JSONObject o = nv.getJSONObject(i);
            Nivel n = new Nivel();
            n.n = o.getInt("nivel");
            n.escala = (float) o.getDouble("escala");
            n.nx = o.getInt("nx");
            n.ny = o.getInt("ny");
            String[] arqs = c.getAssets().list(base + "t" + n.n);
            if (arqs != null) for (String a : arqs) n.blocos.add(a.replace(".png", ""));
            p.niveis.add(n);
        }
        JSONArray am = new JSONArray(ler(c, base + "ambientes.json"));
        for (int i = 0; i < am.length(); i++) {
            JSONObject o = am.getJSONObject(i);
            Ambiente a = new Ambiente();
            a.id = o.getInt("id");
            a.nome = o.getString("nome");
            a.x = (float) o.getDouble("x") - ox;
            a.y = (float) o.getDouble("y") - oy;
            JSONArray polys = o.getJSONArray("poligonos");
            boolean primeiro = true;
            for (int k = 0; k < polys.length(); k++) {
                JSONArray pts = polys.getJSONArray(k);
                float[] f = new float[pts.length() * 2];
                for (int m = 0; m < pts.length(); m++) {
                    JSONArray pt = pts.getJSONArray(m);
                    f[2 * m] = (float) pt.getDouble(0) - ox;
                    f[2 * m + 1] = (float) pt.getDouble(1) - oy;
                }
                if (f.length < 6) continue;
                a.poligonos.add(f);
                a.path.moveTo(f[0], f[1]);
                for (int m = 1; m < f.length / 2; m++) a.path.lineTo(f[2 * m], f[2 * m + 1]);
                a.path.close();
                RectF r = new RectF();
                a.path.computeBounds(r, true);
                if (primeiro) { a.limites.set(r); primeiro = false; } else a.limites.union(r);
            }
            if (primeiro) a.limites.set(a.x - 5, a.y - 5, a.x + 5, a.y + 5);
            p.ambientes.add(a);
            p.porId.put(a.id, a);
        }
        return p;
    }

    /** Ambiente no ponto tocado; se cair numa parede, pega o mais próximo até ~40 cm. */
    Ambiente achar(float x, float y) {
        for (Ambiente a : ambientes) if (a.contem(x, y)) return a;
        Ambiente best = null;
        float bd = 13f;
        for (Ambiente a : ambientes) {
            RectF r = a.limites;
            if (x < r.left - bd || x > r.right + bd || y < r.top - bd || y > r.bottom + bd) continue;
            float d = a.distancia(x, y);
            if (d < bd) { bd = d; best = a; }
        }
        return best;
    }

    List<Ambiente> ordenados() {
        List<Ambiente> l = new ArrayList<>(ambientes);
        l.sort((a, b) -> a.nome.compareToIgnoreCase(b.nome));
        return l;
    }

    static boolean dentro(float[] p, float x, float y) {
        boolean c = false;
        int n = p.length / 2;
        for (int i = 0, j = n - 1; i < n; j = i++) {
            float xi = p[2 * i], yi = p[2 * i + 1], xj = p[2 * j], yj = p[2 * j + 1];
            if (((yi > y) != (yj > y)) && (x < (xj - xi) * (y - yi) / (yj - yi) + xi)) c = !c;
        }
        return c;
    }

    static float distSeg(float px, float py, float ax, float ay, float bx, float by) {
        float dx = bx - ax, dy = by - ay;
        float l2 = dx * dx + dy * dy;
        float t = l2 == 0 ? 0 : Math.max(0, Math.min(1, ((px - ax) * dx + (py - ay) * dy) / l2));
        float qx = ax + t * dx - px, qy = ay + t * dy - py;
        return (float) Math.sqrt(qx * qx + qy * qy);
    }

    static String ler(Context c, String caminho) throws IOException {
        try (InputStream in = c.getAssets().open(caminho)) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int r;
            while ((r = in.read(buf)) > 0) b.write(buf, 0, r);
            return new String(b.toByteArray(), StandardCharsets.UTF_8);
        }
    }
}
