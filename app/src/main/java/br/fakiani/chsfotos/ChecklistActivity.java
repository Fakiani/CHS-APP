package br.fakiani.chsfotos;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Checklist de um ambiente: itens da medição com % e lançamento pela barra. */
public class ChecklistActivity extends Activity {

    private String andar, nome;
    private int amb;
    private LinearLayout lista;
    private TextView resumo;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        andar = getIntent().getStringExtra("andar");
        amb = getIntent().getIntExtra("amb", -1);
        nome = getIntent().getStringExtra("nome");
        setTitle("Checklist – " + nome);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Ui.FUNDO);
        LinearLayout raiz = new LinearLayout(this);
        raiz.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 14);
        raiz.setPadding(p, p, p, p);
        resumo = Ui.texto(this, "", 15, Ui.AZUL, true);
        raiz.addView(resumo);
        lista = new LinearLayout(this);
        lista.setOrientation(LinearLayout.VERTICAL);
        raiz.addView(lista);
        sv.addView(raiz);
        setContentView(sv);
    }

    @Override protected void onResume() {
        super.onResume();
        montar();
    }

    private void montar() {
        lista.removeAllViews();
        List<Medicao.ItemAmb> l = Medicao.doAmbiente(this, andar, amb);
        int max = Medicao.maximo(this);
        if (l.isEmpty()) {
            resumo.setText("");
            TextView t = Ui.texto(this, "Nenhum item da medição neste ambiente.\n\nUse \"Adicionar item\" no menu acima para incluir itens.", 16, Ui.CINZA, false);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, Ui.dp(this, 50), 0, 0);
            lista.addView(t);
            return;
        }
        int concl = 0;
        for (Medicao.ItemAmb x : l) if (x.pct >= max) concl++;
        resumo.setText("Avanço geral: " + Medicao.fmtPct(Medicao.geral(l)) + "   ·   " + concl + " de " + l.size() + " concluídos");
        for (Medicao.ItemAmb x : l) lista.addView(cartao(x, max));
    }

    private View cartao(Medicao.ItemAmb x, int max) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 14);
        card.setPadding(p, p, p, p);
        card.setBackground(Ui.fundo(this, Ui.BRANCO, 12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = Ui.dp(this, 10);
        card.setLayoutParams(lp);

        LinearLayout l1 = new LinearLayout(this);
        l1.setOrientation(LinearLayout.HORIZONTAL);
        TextView t = Ui.texto(this, x.item.titulo(), 16, Ui.TEXTO, true);
        l1.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        TextView pct = Ui.texto(this, Medicao.fmtPct(x.pct), 20, corPct(x.pct, max), true);
        pct.setPadding(Ui.dp(this, 10), 0, 0, 0);
        l1.addView(pct);
        card.addView(l1);

        ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(1000);
        pb.setProgress(Math.round(x.pct * 10));
        pb.setProgressTintList(android.content.res.ColorStateList.valueOf(corPct(x.pct, max)));
        LinearLayout.LayoutParams lpb = new LinearLayout.LayoutParams(-1, Ui.dp(this, 10));
        lpb.topMargin = Ui.dp(this, 6);
        card.addView(pb, lpb);

        StringBuilder sub = new StringBuilder();
        if (x.qtd != null) sub.append("Qtd. ").append(Medicao.fmtNum(x.qtd)).append(" ").append(x.item.unidade);
        else if (!x.item.unidade.isEmpty()) sub.append("Unid. ").append(x.item.unidade);
        if (x.ultData != null) sub.append(sub.length() > 0 ? "  ·  " : "").append("atualizado em ").append(Ui.dataBr(x.ultData));
        if (x.liberada) sub.append(sub.length() > 0 ? "  ·  " : "").append("retenção liberada");
        else if (x.pct >= max && max < 100) sub.append(sub.length() > 0 ? "  ·  " : "").append("concluído, retenção pendente");
        if (sub.length() > 0) card.addView(Ui.texto(this, sub.toString(), 13, Ui.CINZA, false));
        if (x.ultObs != null) {
            TextView o = Ui.texto(this, "“" + x.ultObs + "”", 13, Ui.CINZA, false);
            o.setMaxLines(2);
            card.addView(o);
        }
        card.setOnClickListener(v -> lancar(x));
        card.setOnLongClickListener(v -> { opcoes(x); return true; });
        return card;
    }

    static int corPct(float pct, int max) {
        if (pct >= 99.95f) return 0xFF1B6E3A;
        if (pct >= max) return Ui.VERDE;
        if (pct <= 0) return Ui.CINZA;
        return android.graphics.Color.HSVToColor(new float[]{Math.min(110f, pct / max * 110f), 0.85f, 0.80f});
    }

    // ---------- lançamento ----------
    private void lancar(Medicao.ItemAmb x) {
        final int max = Medicao.maximo(this);
        final float ret = Medicao.retencao(this);
        final int[] valor = {Math.min(max, Math.round(x.pct))};
        final long[] ts = {System.currentTimeMillis()};

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 20);
        box.setPadding(p, Ui.dp(this, 6), p, 0);
        box.addView(Ui.texto(this, nome + (x.qtd != null ? "  ·  " + Medicao.fmtNum(x.qtd) + " " + x.item.unidade : ""), 14, Ui.CINZA, false));

        TextView grande = Ui.texto(this, "", 40, Ui.AZUL, true);
        grande.setGravity(Gravity.CENTER);
        box.addView(grande);
        TextView atual = Ui.texto(this, "Atual: " + Medicao.fmtPct(x.pct) + (x.liberada ? " (retenção liberada)" : ""), 13, Ui.CINZA, false);
        atual.setGravity(Gravity.CENTER);
        box.addView(atual);

        SeekBar sb = new SeekBar(this);
        sb.setMax(max);
        sb.setProgress(valor[0]);
        LinearLayout linha = new LinearLayout(this);
        linha.setOrientation(LinearLayout.HORIZONTAL);
        linha.setGravity(Gravity.CENTER_VERTICAL);
        Button menos = Ui.botao(this, "−", 0xFFE7ECF5, Ui.AZUL);
        Button mais = Ui.botao(this, "+", 0xFFE7ECF5, Ui.AZUL);
        linha.addView(menos, new LinearLayout.LayoutParams(Ui.dp(this, 46), Ui.dp(this, 46)));
        linha.addView(sb, new LinearLayout.LayoutParams(0, Ui.dp(this, 46), 1));
        linha.addView(mais, new LinearLayout.LayoutParams(Ui.dp(this, 46), Ui.dp(this, 46)));
        LinearLayout.LayoutParams lpl = new LinearLayout.LayoutParams(-1, -2);
        lpl.topMargin = Ui.dp(this, 12);
        box.addView(linha, lpl);
        TextView escala = Ui.texto(this, "Barra de 0 a " + max + "%" + (ret > 0 ? " (retenção de " + Medicao.fmtPct(ret) + ")" : ""), 12, Ui.CINZA, false);
        escala.setGravity(Gravity.CENTER);
        box.addView(escala);

        Button data = Ui.botao(this, "", Ui.BRANCO, Ui.AZUL);
        Runnable mostrarData = () -> {
            String d = Db.data(ts[0]);
            data.setText("Data do lançamento:  " + Ui.dataBr(d) + (d.equals(Db.hoje()) ? " (hoje)" : ""));
        };
        mostrarData.run();
        data.setOnClickListener(v -> Exportar.escolherData(this, Db.data(ts[0]), iso -> {
            Calendar agora = Calendar.getInstance();
            Calendar cal = Calendar.getInstance();
            String[] pt = iso.split("-");
            cal.set(Integer.parseInt(pt[0]), Integer.parseInt(pt[1]) - 1, Integer.parseInt(pt[2]),
                    agora.get(Calendar.HOUR_OF_DAY), agora.get(Calendar.MINUTE), agora.get(Calendar.SECOND));
            ts[0] = cal.getTimeInMillis();
            mostrarData.run();
        }));
        box.addView(data, new LinearLayout.LayoutParams(-1, Ui.dp(this, 44)));

        EditText obs = new EditText(this);
        obs.setHint("Observação (opcional)");
        obs.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        obs.setMaxLines(4);
        box.addView(obs);

        Runnable mostrar = () -> {
            grande.setText(valor[0] + "%");
            grande.setTextColor(corPct(valor[0], max));
        };
        mostrar.run();
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int v, boolean user) {
                if (user) {
                    int snap = Math.round(v / 5f) * 5;
                    if (Math.abs(v - snap) <= 1 && snap <= max) v = snap;
                    valor[0] = v;
                }
                mostrar.run();
            }
            public void onStartTrackingTouch(SeekBar s) { }
            public void onStopTrackingTouch(SeekBar s) { s.setProgress(valor[0]); }
        });
        menos.setOnClickListener(v -> { valor[0] = Math.max(0, valor[0] - 1); sb.setProgress(valor[0]); mostrar.run(); });
        mais.setOnClickListener(v -> { valor[0] = Math.min(max, valor[0] + 1); sb.setProgress(valor[0]); mostrar.run(); });

        // histórico
        List<Medicao.Lanc> hist = Medicao.historico(this, x.id);
        if (!hist.isEmpty()) {
            TextView th = Ui.texto(this, "Histórico (toque e segure para apagar um lançamento)", 13, Ui.AZUL, true);
            th.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 4));
            box.addView(th);
            for (Medicao.Lanc l : hist) {
                TextView tl = Ui.texto(this, Ui.dataBr(l.data) + " " + Db.hora(l.ts) + "   " + Medicao.fmtPct(l.pct)
                        + (l.liberacao ? "  (liberação da retenção)" : "") + (l.obs != null ? "\n    " + l.obs : ""), 13, Ui.TEXTO, false);
                tl.setPadding(0, Ui.dp(this, 3), 0, Ui.dp(this, 3));
                tl.setOnLongClickListener(v -> {
                    new AlertDialog.Builder(this).setTitle("Apagar lançamento?")
                            .setMessage(Ui.dataBr(l.data) + " – " + Medicao.fmtPct(l.pct))
                            .setPositiveButton("Apagar", (d, w) -> { Medicao.excluirLanc(this, l.id); tl.setVisibility(View.GONE); montar(); })
                            .setNegativeButton("Cancelar", null).show();
                    return true;
                });
                box.addView(tl);
            }
        }

        ScrollView sv = new ScrollView(this);
        sv.addView(box);
        AlertDialog.Builder bd = new AlertDialog.Builder(this).setTitle(x.item.titulo()).setView(sv)
                .setPositiveButton("Salvar", (d, w) -> {
                    Medicao.lancar(this, x.id, ts[0], valor[0], false, obs.getText().toString());
                    Toast.makeText(this, "Lançado: " + valor[0] + "%", Toast.LENGTH_SHORT).show();
                    montar();
                })
                .setNegativeButton("Cancelar", null);
        if (ret > 0 && !x.liberada && x.pct >= max) {
            bd.setNeutralButton("Liberar retenção", (d, w) -> new AlertDialog.Builder(this).setTitle("Liberar retenção?")
                    .setMessage(x.item.titulo() + "\n" + nome + "\n\nO item passa de " + Medicao.fmtPct(x.pct) + " para 100%.")
                    .setPositiveButton("Liberar", (d2, w2) -> {
                        Medicao.lancar(this, x.id, ts[0], 100f, true, obs.getText().toString());
                        Toast.makeText(this, "Retenção liberada: 100%", Toast.LENGTH_SHORT).show();
                        montar();
                    })
                    .setNegativeButton("Cancelar", null).show());
        }
        bd.show();
    }

    // ---------- opções do item no ambiente ----------
    private void opcoes(Medicao.ItemAmb x) {
        String[] op = {"Alterar quantidade neste ambiente", "Remover item deste ambiente"};
        new AlertDialog.Builder(this).setTitle(x.item.titulo()).setItems(op, (d, w) -> {
            if (w == 0) {
                EditText e = new EditText(this);
                e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
                e.setText(x.qtd == null ? "" : Medicao.fmtNum(x.qtd));
                e.setHint("Quantidade (" + x.item.unidade + ")");
                LinearLayout box = new LinearLayout(this);
                int p = Ui.dp(this, 20);
                box.setPadding(p, 0, p, 0);
                box.addView(e, new LinearLayout.LayoutParams(-1, -2));
                new AlertDialog.Builder(this).setTitle("Quantidade em " + nome).setView(box)
                        .setPositiveButton("Salvar", (d2, w2) -> { Medicao.definirQtd(this, x.id, Medicao.lerNum(e.getText().toString())); montar(); })
                        .setNegativeButton("Cancelar", null).show();
            } else {
                new AlertDialog.Builder(this).setTitle("Remover deste ambiente?")
                        .setMessage(x.item.titulo() + "\n\nOs lançamentos deste item neste ambiente também serão apagados.")
                        .setPositiveButton("Remover", (d2, w2) -> { Medicao.desvincular(this, x.id); montar(); })
                        .setNegativeButton("Cancelar", null).show();
            }
        }).show();
    }

    // ---------- adicionar itens ----------
    @Override public boolean onCreateOptionsMenu(Menu m) {
        m.add(0, 1, 0, "Adicionar item").setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM);
        m.add(0, 2, 0, "Itens da medição");
        return true;
    }

    @Override public boolean onOptionsItemSelected(MenuItem it) {
        if (it.getItemId() == 1) { adicionar(); return true; }
        if (it.getItemId() == 2) { startActivity(new Intent(this, ItensActivity.class).putExtra("andar", andar)); return true; }
        return super.onOptionsItemSelected(it);
    }

    private void adicionar() {
        List<Medicao.Item> todos = Medicao.itens(this, andar);
        Set<Long> ja = new HashSet<>();
        for (Medicao.ItemAmb x : Medicao.doAmbiente(this, andar, amb)) ja.add(x.itemId);
        List<Medicao.Item> livres = new ArrayList<>();
        for (Medicao.Item i : todos) if (!ja.contains(i.id)) livres.add(i);
        if (livres.isEmpty()) {
            new AlertDialog.Builder(this).setTitle("Adicionar item")
                    .setMessage(todos.isEmpty() ? "Ainda não há itens cadastrados. Crie um item novo." : "Todos os itens já estão neste ambiente. Crie um item novo?")
                    .setPositiveButton("Novo item", (d, w) -> ItensActivity.editarItem(this, andar, null, id -> {
                        Medicao.vincular(this, id, amb, nome, null);
                        montar();
                    }))
                    .setNegativeButton("Cancelar", null).show();
            return;
        }
        String[] nomes = new String[livres.size()];
        boolean[] marc = new boolean[livres.size()];
        for (int i = 0; i < livres.size(); i++) nomes[i] = livres.get(i).titulo();
        new AlertDialog.Builder(this).setTitle("Itens para " + nome)
                .setMultiChoiceItems(nomes, marc, (d, w, ch) -> marc[w] = ch)
                .setPositiveButton("Adicionar", (d, w) -> {
                    int n = 0;
                    for (int i = 0; i < livres.size(); i++) if (marc[i]) { Medicao.vincular(this, livres.get(i).id, amb, nome, null); n++; }
                    Toast.makeText(this, Ui.plural(n, "item adicionado", "itens adicionados"), Toast.LENGTH_SHORT).show();
                    montar();
                })
                .setNeutralButton("Novo item", (d, w) -> ItensActivity.editarItem(this, andar, null, id -> {
                    Medicao.vincular(this, id, amb, nome, null);
                    montar();
                }))
                .setNegativeButton("Cancelar", null).show();
    }
}
