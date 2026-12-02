package br.fakiani.chsfotos;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Histórico de fotos de um ambiente, da data mais recente para a mais antiga. */
public class AmbienteActivity extends Activity {

    private String andar, nome;
    private int amb;
    private LinearLayout lista;
    private List<Db.Foto> fotos = new ArrayList<>();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        andar = getIntent().getStringExtra("andar");
        amb = getIntent().getIntExtra("amb", -1);
        nome = getIntent().getStringExtra("nome");
        setTitle(nome);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Ui.FUNDO);
        lista = new LinearLayout(this);
        lista.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 14);
        lista.setPadding(p, 0, p, p);
        sv.addView(lista);
        setContentView(sv);
    }

    @Override protected void onResume() {
        super.onResume();
        lista.removeAllViews();
        fotos = Db.get(this).doAmbiente(andar, amb);
        if (fotos.isEmpty()) {
            TextView t = Ui.texto(this, "Nenhuma foto neste ambiente.", 16, Ui.CINZA, false);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, Ui.dp(this, 60), 0, 0);
            lista.addView(t);
            invalidateOptionsMenu();
            return;
        }
        Map<String, List<Db.Foto>> porData = new LinkedHashMap<>();
        for (Db.Foto f : fotos) porData.computeIfAbsent(f.data, k -> new ArrayList<>()).add(f);
        int largura = getResources().getDisplayMetrics().widthPixels - Ui.dp(this, 28);
        for (Map.Entry<String, List<Db.Foto>> e : porData.entrySet()) {
            List<Db.Foto> g = e.getValue();
            String d = e.getKey();
            lista.addView(Ui.cabecalhoSecao(this, Ui.dataBr(d), Ui.diaSemana(d) + "  ·  " + Ui.plural(g.size(), "foto", "fotos"), "Compartilhar",
                    v -> startActivity(Midia.compartilharFotos(g, "CHS – " + nome + " – " + Ui.dataBr(d)))));
            lista.addView(Ui.grade(this, g, 4, largura));
        }
        invalidateOptionsMenu();
    }

    @Override public boolean onCreateOptionsMenu(Menu m) {
        if (!fotos.isEmpty()) m.add(0, 1, 0, "Compartilhar tudo").setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM);
        return true;
    }

    @Override public boolean onOptionsItemSelected(MenuItem it) {
        if (it.getItemId() == 1) {
            startActivity(Midia.compartilharFotos(fotos, "CHS – " + nome));
            return true;
        }
        return super.onOptionsItemSelected(it);
    }
}
