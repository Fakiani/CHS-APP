package br.fakiani.chsfotos;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.LruCache;
import android.util.Size;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

final class Ui {
    static final int AZUL = 0xFF14213D, LARANJA = 0xFFE87722, VERDE = 0xFF2A9D4E, CINZA = 0xFF5B6573,
            FUNDO = 0xFFF2F3F5, BRANCO = 0xFFFFFFFF, TEXTO = 0xFF222222;

    static final Handler main = new Handler(Looper.getMainLooper());
    static final ExecutorService fundo = Executors.newFixedThreadPool(3);

    static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics()));
    }

    static TextView texto(Context c, String s, float sp, int cor, boolean negrito) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(cor);
        if (negrito) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    static GradientDrawable fundo(Context c, int cor, float raio) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(cor);
        g.setCornerRadius(dp(c, raio));
        return g;
    }

    static Button botao(Context c, String s, int bg, int fg) {
        Button b = new Button(c);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setTextColor(fg);
        b.setBackground(fundo(c, bg, 22));
        b.setStateListAnimator(null);
        int p = dp(c, 14);
        b.setPadding(p, 0, p, 0);
        b.setMinHeight(dp(c, 46));
        return b;
    }

    static LinearLayout.LayoutParams peso(Context c, float margem) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        lp.setMargins(dp(c, margem), 0, dp(c, margem), 0);
        return lp;
    }

    static String dataBr(String iso) {
        try {
            Date d = new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(iso);
            return new SimpleDateFormat("dd/MM/yyyy", Locale.US).format(d);
        } catch (Exception e) { return iso; }
    }

    static String diaSemana(String iso) {
        try {
            Date d = new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(iso);
            return new SimpleDateFormat("EEEE", new Locale("pt", "BR")).format(d);
        } catch (Exception e) { return ""; }
    }

    static String plural(int n, String um, String varios) { return n + " " + (n == 1 ? um : varios); }

    // ---------- miniaturas ----------
    private static final LruCache<String, Bitmap> miniaturas = new LruCache<String, Bitmap>(24 * 1024 * 1024) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };

    static void miniatura(Context c, ImageView iv, Uri uri, int px) {
        final String key = uri + "#" + px;
        iv.setTag(key);
        Bitmap b = miniaturas.get(key);
        if (b != null) { iv.setImageBitmap(b); return; }
        iv.setImageDrawable(new ColorDrawable(0xFFDDDFE3));
        final Context app = c.getApplicationContext();
        fundo.execute(() -> {
            Bitmap bm = null;
            try { bm = app.getContentResolver().loadThumbnail(uri, new Size(px, px), null); } catch (Exception ignored) { }
            final Bitmap f = bm;
            main.post(() -> {
                if (f != null) miniaturas.put(key, f);
                if (key.equals(iv.getTag())) {
                    if (f != null) iv.setImageBitmap(f); else iv.setImageDrawable(new ColorDrawable(0xFFF5C6C6));
                }
            });
        });
    }

    static void limparMiniaturas() { miniaturas.evictAll(); }

    /** Grade de miniaturas; toque abre a foto. */
    static View grade(Activity a, List<Db.Foto> fotos, int colunas, int larguraDisponivel) {
        LinearLayout v = new LinearLayout(a);
        v.setOrientation(LinearLayout.VERTICAL);
        int gap = dp(a, 4);
        int lado = (larguraDisponivel - gap * (colunas - 1)) / colunas;
        LinearLayout linha = null;
        for (int i = 0; i < fotos.size(); i++) {
            if (i % colunas == 0) {
                linha = new LinearLayout(a);
                linha.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, lado);
                lp.bottomMargin = gap;
                v.addView(linha, lp);
            }
            final Db.Foto f = fotos.get(i);
            ImageView iv = new ImageView(a);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(lado, lado);
            if (i % colunas != 0) lp.leftMargin = gap;
            linha.addView(iv, lp);
            miniatura(a, iv, f.uri, 320);
            iv.setOnClickListener(x -> a.startActivity(new Intent(a, FotoActivity.class).putExtra("id", f.id)));
        }
        return v;
    }

    /** Lista de ambientes com busca. */
    static void escolherAmbiente(Activity a, Planta p, String titulo, Consumer<Planta.Ambiente> cb) {
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(a, 16);
        box.setPadding(pad, dp(a, 8), pad, 0);
        EditText busca = new EditText(a);
        busca.setHint("Buscar (ex.: quarto 121, copa)");
        busca.setSingleLine(true);
        box.addView(busca);
        ListView lv = new ListView(a);
        ArrayAdapter<Planta.Ambiente> ad = new ArrayAdapter<>(a, android.R.layout.simple_list_item_1, p.ordenados());
        lv.setAdapter(ad);
        box.addView(lv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 380)));
        AlertDialog d = new AlertDialog.Builder(a).setTitle(titulo).setView(box).setNegativeButton("Cancelar", null).create();
        busca.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int st, int c, int af) { }
            public void onTextChanged(CharSequence s, int st, int b, int c) { ad.getFilter().filter(s); }
            public void afterTextChanged(Editable e) { }
        });
        lv.setOnItemClickListener((parent, view, pos, id) -> {
            d.dismiss();
            cb.accept(ad.getItem(pos));
        });
        d.show();
    }

    static View divisor(Context c) {
        View v = new View(c);
        v.setBackgroundColor(0xFFE0E2E6);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 1)));
        return v;
    }

    static LinearLayout cabecalhoSecao(Activity a, String titulo, String sub, String acao, View.OnClickListener l) {
        LinearLayout h = new LinearLayout(a);
        h.setOrientation(LinearLayout.HORIZONTAL);
        h.setGravity(Gravity.CENTER_VERTICAL);
        h.setPadding(0, dp(a, 14), 0, dp(a, 8));
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(texto(a, titulo, 17, AZUL, true));
        if (sub != null) col.addView(texto(a, sub, 13, CINZA, false));
        h.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        if (acao != null) {
            Button b = botao(a, acao, 0xFFE7ECF5, AZUL);
            b.setTextSize(14);
            b.setMinHeight(dp(a, 38));
            b.setOnClickListener(l);
            h.addView(b, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(a, 38)));
        }
        return h;
    }

    static int corTexto(boolean claro) { return claro ? Color.WHITE : TEXTO; }
}
