package br.fakiani.chsfotos;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.graphics.Matrix;
import android.graphics.RectF;
import android.os.Bundle;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** Foto em tela cheia, com zoom, compartilhar, mover de ambiente e excluir. */
public class FotoActivity extends Activity {

    private Db.Foto foto;
    private ImageView img;
    private TextView legenda;
    private Bitmap bmp;
    private final Matrix m = new Matrix();
    private final float[] mv = new float[9];
    private float base = 1f;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        foto = Db.get(this).porId(getIntent().getLongExtra("id", -1));
        if (foto == null) { finish(); return; }
        FrameLayout raiz = new FrameLayout(this);
        raiz.setBackgroundColor(0xFF000000);
        img = new ImageView(this);
        img.setScaleType(ImageView.ScaleType.MATRIX);
        raiz.addView(img, new FrameLayout.LayoutParams(-1, -1));
        legenda = Ui.texto(this, "", 14, Ui.BRANCO, false);
        legenda.setBackgroundColor(0x99000000);
        int p = Ui.dp(this, 12);
        legenda.setPadding(p, p, p, p);
        raiz.addView(legenda, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        setContentView(raiz);
        atualizarLegenda();

        ScaleGestureDetector sg = new ScaleGestureDetector(this, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector d) {
                m.getValues(mv);
                float s = mv[Matrix.MSCALE_X];
                float ns = Math.max(base, Math.min(base * 8, s * d.getScaleFactor()));
                float f = ns / s;
                m.postScale(f, f, d.getFocusX(), d.getFocusY());
                limitar();
                return true;
            }
        });
        GestureDetector gd = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onScroll(MotionEvent e1, MotionEvent e2, float dx, float dy) {
                m.postTranslate(-dx, -dy);
                limitar();
                return true;
            }
            @Override public boolean onDoubleTap(MotionEvent e) {
                m.getValues(mv);
                if (mv[Matrix.MSCALE_X] > base * 1.1f) ajustar();
                else { m.postScale(2.5f, 2.5f, e.getX(), e.getY()); limitar(); }
                return true;
            }
        });
        img.setOnTouchListener((v, e) -> {
            sg.onTouchEvent(e);
            if (!sg.isInProgress()) gd.onTouchEvent(e);
            return true;
        });
        img.addOnLayoutChangeListener((v, l, t, r, bt, ol, ot, or, ob) -> { if (r - l != or - ol || bt - t != ob - ot) ajustar(); });

        final int max = Math.max(getResources().getDisplayMetrics().widthPixels, getResources().getDisplayMetrics().heightPixels) * 2;
        Ui.fundo.execute(() -> {
            Bitmap bm = null;
            try {
                bm = ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(), foto.uri), (dec, info, src) -> {
                    int w = info.getSize().getWidth(), h = info.getSize().getHeight();
                    float s = Math.min(1f, (float) max / Math.max(w, h));
                    dec.setTargetSize(Math.max(1, Math.round(w * s)), Math.max(1, Math.round(h * s)));
                });
            } catch (Exception ignored) { }
            final Bitmap f = bm;
            Ui.main.post(() -> {
                if (isFinishing()) return;
                if (f == null) { Toast.makeText(this, "Não foi possível abrir a foto (o arquivo foi apagado da galeria?)", Toast.LENGTH_LONG).show(); return; }
                bmp = f;
                img.setImageBitmap(f);
                ajustar();
            });
        });
    }

    private void atualizarLegenda() {
        setTitle(foto.ambNome);
        legenda.setText(foto.ambNome + "  ·  " + Ui.dataBr(foto.data) + "  " + foto.hora + "\n" + (foto.arquivo == null ? "" : foto.arquivo));
    }

    private void ajustar() {
        if (bmp == null || img.getWidth() == 0) return;
        float s = Math.min((float) img.getWidth() / bmp.getWidth(), (float) img.getHeight() / bmp.getHeight());
        base = s;
        m.setScale(s, s);
        m.postTranslate((img.getWidth() - bmp.getWidth() * s) / 2f, (img.getHeight() - bmp.getHeight() * s) / 2f);
        img.setImageMatrix(m);
    }

    private void limitar() {
        if (bmp == null) return;
        RectF r = new RectF(0, 0, bmp.getWidth(), bmp.getHeight());
        m.mapRect(r);
        float w = img.getWidth(), h = img.getHeight(), dx = 0, dy = 0;
        if (r.width() <= w) dx = (w - r.width()) / 2f - r.left;
        else if (r.left > 0) dx = -r.left;
        else if (r.right < w) dx = w - r.right;
        if (r.height() <= h) dy = (h - r.height()) / 2f - r.top;
        else if (r.top > 0) dy = -r.top;
        else if (r.bottom < h) dy = h - r.bottom;
        m.postTranslate(dx, dy);
        img.setImageMatrix(m);
    }

    @Override public boolean onCreateOptionsMenu(Menu menu) {
        menu.add(0, 1, 0, "Compartilhar").setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM);
        menu.add(0, 2, 0, "Mover para outro ambiente");
        menu.add(0, 3, 0, "Excluir");
        return true;
    }

    @Override public boolean onOptionsItemSelected(MenuItem it) {
        switch (it.getItemId()) {
            case 1: {
                List<Db.Foto> l = new ArrayList<>();
                l.add(foto);
                startActivity(Midia.compartilharFotos(l, "CHS – " + foto.ambNome + " – " + Ui.dataBr(foto.data)));
                return true;
            }
            case 2:
                try {
                    Planta p = Planta.carregar(this, foto.andar);
                    Ui.escolherAmbiente(this, p, "Mover para", a -> {
                        Db.get(this).mover(foto.id, a.id, a.nome);
                        foto.ambId = a.id;
                        foto.ambNome = a.nome;
                        atualizarLegenda();
                        Toast.makeText(this, "Foto movida para " + a.nome, Toast.LENGTH_SHORT).show();
                    });
                } catch (Exception e) {
                    Toast.makeText(this, "Erro: " + e.getMessage(), Toast.LENGTH_LONG).show();
                }
                return true;
            case 3:
                new AlertDialog.Builder(this).setTitle("Excluir foto?")
                        .setMessage("A foto será apagada do app e da galeria do celular.")
                        .setPositiveButton("Excluir", (d, w) -> {
                            Midia.apagar(this, foto.uri);
                            Db.get(this).excluir(foto.id);
                            Ui.limparMiniaturas();
                            finish();
                        })
                        .setNegativeButton("Cancelar", null).show();
                return true;
        }
        return super.onOptionsItemSelected(it);
    }
}
