package br.fakiani.chsfotos;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.widget.OverScroller;

import java.io.InputStream;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Mostra a planta em blocos, com zoom e arrasto pelos dedos. */
public class PlanView extends View {

    interface Listener { void onToque(float x, float y, Planta.Ambiente a); }

    private Planta planta;
    private Listener listener;
    private final Matrix m = new Matrix();
    private final Matrix inv = new Matrix();
    private final float[] mv = new float[9];
    private final LruCache<String, Bitmap> cache = new LruCache<String, Bitmap>(64 * 1024 * 1024) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };
    private final Set<String> carregando = new HashSet<>();
    private final ExecutorService ex = Executors.newFixedThreadPool(2);
    private final Handler h = new Handler(Looper.getMainLooper());
    private final ScaleGestureDetector sg;
    private final GestureDetector gd;
    private final OverScroller scroller;
    private boolean ajustado;
    private float escalaMin = 0.1f, escalaMax = 9f;

    private Planta.Ambiente selecionado;
    private Set<Integer> comFotos = new HashSet<>();
    private float[] pinos = new float[0];
    private float[] marca;   // último ponto tocado no modo cadastro
    private java.util.Map<Integer, Float> avanco;   // % por ambiente (planta colorida); null = cor das fotos
    private int maxPct = 95;
    private final Paint pAvanco = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Paint pBloco = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint pTinta = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pSel = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pSelBorda = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pPino = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pPinoBorda = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF tmp = new RectF();
    private final float dens;

    public PlanView(Context c) {
        super(c);
        dens = c.getResources().getDisplayMetrics().density;
        pTinta.setColor(0x332A9D4E);
        pSel.setColor(0x40E87722);
        pSelBorda.setColor(0xFFE87722);
        pSelBorda.setStyle(Paint.Style.STROKE);
        pPino.setColor(0xFFE87722);
        pPinoBorda.setColor(0xFFFFFFFF);
        pPinoBorda.setStyle(Paint.Style.STROKE);
        scroller = new OverScroller(c);
        sg = new ScaleGestureDetector(c, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector d) {
                zoom(d.getScaleFactor(), d.getFocusX(), d.getFocusY());
                return true;
            }
        });
        gd = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) {
                scroller.forceFinished(true);
                return true;
            }
            @Override public boolean onScroll(MotionEvent e1, MotionEvent e2, float dx, float dy) {
                m.postTranslate(-dx, -dy);
                limitar();
                invalidate();
                return true;
            }
            @Override public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                m.getValues(mv);
                lastFx = 0; lastFy = 0;
                scroller.fling(0, 0, (int) vx, (int) vy, -100000, 100000, -100000, 100000);
                postInvalidateOnAnimation();
                return true;
            }
            @Override public boolean onDoubleTap(MotionEvent e) {
                zoom(2.2f, e.getX(), e.getY());
                return true;
            }
            @Override public boolean onSingleTapConfirmed(MotionEvent e) {
                if (planta == null || listener == null) return false;
                float[] p = {e.getX(), e.getY()};
                m.invert(inv);
                inv.mapPoints(p);
                listener.onToque(p[0], p[1], planta.achar(p[0], p[1]));
                return true;
            }
        });
    }

    private int lastFx, lastFy;

    void configurar(Planta p, Listener l) {
        planta = p;
        listener = l;
        cache.evictAll();
        ajustado = false;
        if (getWidth() > 0) { ajustar(); ajustado = true; }
        invalidate();
    }

    void selecionar(Planta.Ambiente a) { selecionado = a; invalidate(); }
    void marcar(float[] ponto) { marca = ponto; invalidate(); }

    void marcas(Set<Integer> amb, float[] pts) {
        comFotos = amb;
        pinos = pts;
        invalidate();
    }

    void cores(java.util.Map<Integer, Float> pct, int max) {
        avanco = pct;
        maxPct = max;
        invalidate();
    }

    void ajustar() {
        if (planta == null || getWidth() == 0) return;
        float s = Math.min(getWidth() / planta.largura, getHeight() / planta.altura) * 0.96f;
        escalaMin = s * 0.7f;
        m.setScale(s, s);
        m.postTranslate((getWidth() - planta.largura * s) / 2f, (getHeight() - planta.altura * s) / 2f);
        invalidate();
    }

    private float escala() { m.getValues(mv); return mv[Matrix.MSCALE_X]; }

    private void zoom(float f, float fx, float fy) {
        float s = escala();
        float ns = Math.max(escalaMin, Math.min(escalaMax, s * f));
        f = ns / s;
        m.postScale(f, f, fx, fy);
        limitar();
        invalidate();
    }

    /** Mantém o centro da tela sempre sobre a planta. */
    private void limitar() {
        if (planta == null) return;
        tmp.set(0, 0, planta.largura, planta.altura);
        m.mapRect(tmp);
        float cx = getWidth() / 2f, cy = getHeight() / 2f, dx = 0, dy = 0;
        if (tmp.left > cx) dx = cx - tmp.left; else if (tmp.right < cx) dx = cx - tmp.right;
        if (tmp.top > cy) dy = cy - tmp.top; else if (tmp.bottom < cy) dy = cy - tmp.bottom;
        if (dx != 0 || dy != 0) m.postTranslate(dx, dy);
    }

    @Override public void computeScroll() {
        if (scroller.computeScrollOffset()) {
            int x = scroller.getCurrX(), y = scroller.getCurrY();
            m.postTranslate(x - lastFx, y - lastFy);
            lastFx = x; lastFy = y;
            limitar();
            postInvalidateOnAnimation();
        }
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        if (!ajustado && w > 0 && planta != null) { ajustar(); ajustado = true; }
        else { limitar(); invalidate(); }
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        sg.onTouchEvent(e);
        if (!sg.isInProgress()) gd.onTouchEvent(e);
        return true;
    }

    @Override protected void onDraw(Canvas c) {
        c.drawColor(0xFFFFFFFF);
        if (planta == null) return;
        float s = escala();
        m.invert(inv);
        RectF vis = new RectF(0, 0, getWidth(), getHeight());
        inv.mapRect(vis);
        c.save();
        c.concat(m);
        Planta.Nivel base = planta.niveis.get(planta.niveis.size() - 1);
        desenharNivel(c, base, vis);
        Planta.Nivel alvo = planta.niveis.get(0);
        for (int i = planta.niveis.size() - 1; i >= 0; i--) {
            if (planta.niveis.get(i).escala >= s * 0.9f) { alvo = planta.niveis.get(i); break; }
        }
        if (alvo != base) desenharNivel(c, alvo, vis);

        if (avanco != null) {
            for (Planta.Ambiente a : planta.ambientes) {
                Float p = avanco.get(a.id);
                if (p == null) continue;
                pAvanco.setColor((ChecklistActivity.corPct(p, maxPct) & 0x00FFFFFF) | 0x80000000);
                c.drawPath(a.path, pAvanco);
            }
        } else {
            for (Planta.Ambiente a : planta.ambientes)
                if (comFotos.contains(a.id)) c.drawPath(a.path, pTinta);
        }
        if (selecionado != null) {
            pSelBorda.setStrokeWidth(3 * dens / s);
            c.drawPath(selecionado.path, pSel);
            c.drawPath(selecionado.path, pSelBorda);
        }
        float r = 5 * dens / s;
        pPinoBorda.setStrokeWidth(1.5f * dens / s);
        for (int i = 0; i + 1 < pinos.length; i += 2) {
            c.drawCircle(pinos[i], pinos[i + 1], r, pPino);
            c.drawCircle(pinos[i], pinos[i + 1], r, pPinoBorda);
        }
        if (marca != null) {
            pSelBorda.setStrokeWidth(2.5f * dens / s);
            c.drawCircle(marca[0], marca[1], r * 1.8f, pSelBorda);
        }
        c.restore();
    }

    private void desenharNivel(Canvas c, Planta.Nivel n, RectF vis) {
        float ts = planta.tile / n.escala;
        int x0 = Math.max(0, (int) Math.floor(vis.left / ts));
        int x1 = Math.min(n.nx - 1, (int) Math.floor(vis.right / ts));
        int y0 = Math.max(0, (int) Math.floor(vis.top / ts));
        int y1 = Math.min(n.ny - 1, (int) Math.floor(vis.bottom / ts));
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                String nome = x + "_" + y;
                if (!n.blocos.contains(nome)) continue;
                String key = n.n + "/" + nome;
                Bitmap b = cache.get(key);
                if (b == null) { pedir(n, nome, key); continue; }
                tmp.set(x * ts, y * ts, x * ts + b.getWidth() / n.escala, y * ts + b.getHeight() / n.escala);
                c.drawBitmap(b, null, tmp, pBloco);
            }
        }
    }

    private void pedir(Planta.Nivel n, String nome, String key) {
        if (!carregando.add(key)) return;
        final Context ctx = getContext().getApplicationContext();
        final String caminho = "plantas/" + planta.id + "/t" + n.n + "/" + nome + ".png";
        ex.execute(() -> {
            Bitmap b = null;
            try (InputStream in = ctx.getAssets().open(caminho)) {
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inPreferredConfig = Bitmap.Config.RGB_565;
                b = BitmapFactory.decodeStream(in, null, o);
            } catch (Exception ignored) { }
            final Bitmap fb = b;
            h.post(() -> {
                carregando.remove(key);
                if (fb != null) { cache.put(key, fb); invalidate(); }
            });
        });
    }
}
