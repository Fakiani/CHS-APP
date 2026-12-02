package br.fakiani.chsfotos;

import android.app.Activity;
import android.app.AlertDialog;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Fotos de uma data, separadas por ambiente. */
public class DiaActivity extends Activity {

    private String andar, data;
    private LinearLayout lista;
    private List<Db.Foto> fotos = new ArrayList<>();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        andar = getIntent().getStringExtra("andar");
        data = getIntent().getStringExtra("data");
        setTitle("Fotos de " + Ui.dataBr(data));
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
        montar();
    }

    private void montar() {
        lista.removeAllViews();
        fotos = Db.get(this).doDia(andar, data);
        if (fotos.isEmpty()) {
            TextView t = Ui.texto(this, "Nenhuma foto nesta data.", 16, Ui.CINZA, false);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, Ui.dp(this, 60), 0, 0);
            lista.addView(t);
            invalidateOptionsMenu();
            return;
        }
        Map<String, List<Db.Foto>> grupos = new LinkedHashMap<>();
        for (Db.Foto f : fotos) grupos.computeIfAbsent(f.ambNome, k -> new ArrayList<>()).add(f);
        List<String> nomes = new ArrayList<>(grupos.keySet());
        Collections.sort(nomes, String::compareToIgnoreCase);
        TextView resumo = Ui.texto(this, Ui.plural(fotos.size(), "foto", "fotos") + " em " + Ui.plural(nomes.size(), "ambiente", "ambientes")
                + ". Use o menu acima para compartilhar tudo ou salvar um ZIP com uma pasta por ambiente.", 13, Ui.CINZA, false);
        resumo.setPadding(0, Ui.dp(this, 12), 0, 0);
        lista.addView(resumo);
        int largura = getResources().getDisplayMetrics().widthPixels - Ui.dp(this, 28);
        for (String nome : nomes) {
            List<Db.Foto> g = grupos.get(nome);
            lista.addView(Ui.cabecalhoSecao(this, nome, Ui.plural(g.size(), "foto", "fotos"), "Compartilhar",
                    v -> startActivity(Midia.compartilharFotos(g, "CHS – " + nome + " – " + Ui.dataBr(data)))));
            lista.addView(Ui.grade(this, g, 4, largura));
        }
        invalidateOptionsMenu();
    }

    @Override public boolean onCreateOptionsMenu(Menu m) {
        if (!fotos.isEmpty()) {
            m.add(0, 1, 0, "Compartilhar tudo").setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM);
            m.add(0, 2, 0, "Salvar ZIP").setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM);
        }
        return true;
    }

    @Override public boolean onOptionsItemSelected(MenuItem it) {
        if (it.getItemId() == 1) {
            startActivity(Midia.compartilharFotos(fotos, "CHS – fotos de " + Ui.dataBr(data)));
            return true;
        }
        if (it.getItemId() == 2) {
            salvarZip();
            return true;
        }
        return super.onOptionsItemSelected(it);
    }

    private void salvarZip() {
        final List<Db.Foto> l = new ArrayList<>(fotos);
        final String nome = "CHS_" + andar + "_" + data + ".zip";
        Toast.makeText(this, "Gerando ZIP…", Toast.LENGTH_SHORT).show();
        Ui.fundo.execute(() -> {
            try {
                Uri u = Midia.zip(this, nome, l);
                Ui.main.post(() -> new AlertDialog.Builder(this).setTitle("ZIP salvo")
                        .setMessage(nome + "\n\nSalvo em Downloads/CHS Fotos, com uma pasta por ambiente.")
                        .setPositiveButton("Compartilhar", (d, w) -> {
                            List<Uri> one = new ArrayList<>();
                            one.add(u);
                            startActivity(Midia.compartilhar(one, "CHS – fotos de " + Ui.dataBr(data), "application/zip"));
                        })
                        .setNegativeButton("OK", null).show());
            } catch (Exception e) {
                Ui.main.post(() -> Toast.makeText(this, "Erro ao gerar o ZIP: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        });
    }
}
