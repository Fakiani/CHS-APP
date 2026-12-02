package br.fakiani.chsfotos;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** Lista das datas com fotos. */
public class DatasActivity extends Activity {

    private String andar;
    private LinearLayout lista;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        andar = getIntent().getStringExtra("andar");
        setTitle("Fotos por data");
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Ui.FUNDO);
        lista = new LinearLayout(this);
        lista.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 14);
        lista.setPadding(p, p, p, p);
        sv.addView(lista);
        setContentView(sv);
    }

    @Override protected void onResume() {
        super.onResume();
        lista.removeAllViews();
        List<Db.Dia> dias = Db.get(this).dias(andar);
        if (dias.isEmpty()) {
            TextView t = Ui.texto(this, "Nenhuma foto cadastrada ainda.\n\nNa planta, ligue o modo cadastro e toque no ambiente para fotografar.", 16, Ui.CINZA, false);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, Ui.dp(this, 60), 0, 0);
            lista.addView(t);
            return;
        }
        String hoje = Db.hoje();
        for (Db.Dia d : dias) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            int p = Ui.dp(this, 16);
            card.setPadding(p, p, p, p);
            card.setBackground(Ui.fundo(this, Ui.BRANCO, 14));
            String titulo = Ui.dataBr(d.data) + (d.data.equals(hoje) ? "  ·  hoje" : "  ·  " + Ui.diaSemana(d.data));
            card.addView(Ui.texto(this, titulo, 18, Ui.AZUL, true));
            card.addView(Ui.texto(this, Ui.plural(d.fotos, "foto", "fotos") + " em " + Ui.plural(d.ambientes, "ambiente", "ambientes"), 14, Ui.CINZA, false));
            card.setOnClickListener(v -> startActivity(new Intent(this, DiaActivity.class).putExtra("andar", andar).putExtra("data", d.data)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = Ui.dp(this, 10);
            lista.addView(card, lp);
        }
    }
}
