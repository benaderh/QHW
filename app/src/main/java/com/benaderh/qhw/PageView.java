package com.benaderh.qhw;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.style.ForegroundColorSpan;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/** Dessine une page : chaque ligne occupe 1/15 de la hauteur, mots justifies de droite a gauche. */
final class PageView extends View {
    private static final int LINES = 15;
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint frame = new Paint(Paint.ANTI_ALIAS_FLAG);
    private List<QuranDb.Line> lines = new ArrayList<>();
    private int page = 1;
    private boolean night;
    private boolean tajweed;
    private Typeface fontNd, fontDo;

    PageView(Context context) {
        super(context);
        // texte net : positionnement sous-pixel, sans hinting
        text.setFlags(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG | Paint.LINEAR_TEXT_FLAG);
        text.setStyle(Paint.Style.FILL_AND_STROKE);
        text.setTextAlign(Paint.Align.RIGHT);
    }

    void show(List<QuranDb.Line> newLines, int newPage, Typeface font, Typeface noDagger,
              Typeface daggerOnly, boolean nightMode,
              boolean tajweedOn) {
        night = nightMode;
        tajweed = tajweedOn;
        fontNd = noDagger;
        fontDo = daggerOnly;
        text.setColor(night ? 0xFFFFFFFF : 0xFF000000);
        lines = newLines;
        page = newPage;
        text.setTypeface(font);
        requestLayout();
        invalidate();
    }

    private boolean landscape() {
        return getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
    }

    /** En paysage, la page prend toute la largeur et defile verticalement. */
    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        if (landscape() && MeasureSpec.getMode(heightSpec) != MeasureSpec.EXACTLY) {
            int width = MeasureSpec.getSize(widthSpec);
            setMeasuredDimension(width, Math.round(width * 0.1f * lines.size()));
        } else {
            super.onMeasure(widthSpec, heightSpec);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float width = getWidth();
        float margin = width * 0.025f;
        float room = width - 2 * margin;
        int rows = landscape() ? Math.max(1, lines.size()) : LINES;
        float lineHeight = Math.min(getHeight() / (float) rows, width * 0.17f);
        float size = Math.min(width * 0.064f, lineHeight * 0.6f);
        float top = (getHeight() - lineHeight * lines.size()) / 2f;

        for (int i = 0; i < lines.size(); i++) {
            QuranDb.Line line = lines.get(i);
            float y = top + i * lineHeight;
            float baseline = y + lineHeight * 0.66f;
            boolean sura = line.type.equals("sura");
            if (sura) {
                frame.setStyle(Paint.Style.FILL);
                frame.setColor(night ? 0xFF12261F : 0xFFE6F0EA);
                canvas.drawRect(margin, y + 3, width - margin, y + lineHeight - 3, frame);
                frame.setStyle(Paint.Style.STROKE);
                frame.setStrokeWidth(2);
                frame.setColor(0xFF2C6E5B);
                canvas.drawRect(margin, y + 3, width - margin, y + lineHeight - 3, frame);
            }
            drawLine(canvas, line, sura, size, margin, room, baseline);
        }
    }

    private void drawLine(Canvas canvas, QuranDb.Line line, boolean sura, float size,
                          float margin, float room, float baseline) {
        // Un numero d'ayah se colle au mot qui le precede ; en debut de ligne il reste seul.
        String[] tokens = line.text.split(" ");
        List<String> list = new ArrayList<>();
        List<String> nums = new ArrayList<>();
        List<String> specs = new ArrayList<>();
        int offset = 0;
        for (String token : tokens) {
            if (isNumber(token) && !list.isEmpty() && nums.get(nums.size() - 1) == null) {
                nums.set(nums.size() - 1, token);
            } else {
                list.add(token);
                nums.add(null);
                String s = null;
                if (tajweed && line.spec != null && line.spec.length() >= offset + token.length()) {
                    s = line.spec.substring(offset, offset + token.length());
                    if (s.replace(".", "").isEmpty()) s = null;
                }
                specs.add(s);
            }
            offset += token.length() + 1;
        }
        int n = list.size();
        String[] words = list.toArray(new String[0]);
        boolean[] sajda = new boolean[n];
        for (int i = 0; i < n; i++) {
            // U+E000 : mot a surligner (prosternation en Warsh)
            sajda[i] = words[i].indexOf('\uE000') >= 0;
            if (sajda[i]) words[i] = words[i].replace("\uE000", "");
        }
        float[] wordW = new float[n];
        float[] numW = new float[n];
        float[] widths = new float[n];
        text.setTextSize(size);
        text.setStrokeWidth(size * 0.006f);
        float total = measure(words, nums, wordW, numW, widths);
        float minGap = size * 0.06f;
        float available = room - minGap * (n - 1);
        if (total > available) {
            text.setTextSize(size * available / total);
            total = measure(words, nums, wordW, numW, widths);
        }
        boolean centered = sura || !line.type.equals("aya") || page < 3
                || n == 1 || total < room * 0.62f;
        float gap = centered ? size * 0.22f : (room - total) / (n - 1);
        float x = centered
                ? margin + (room + total + gap * (n - 1)) / 2f
                : margin + room;
        float numGap = text.getTextSize() * NUM_GAP;
        for (int i = 0; i < n; i++) {
            if (specs.get(i) != null) {
                drawColored(canvas, words[i], specs.get(i), x, baseline, wordW[i]);
            } else {
                canvas.drawText(words[i], x, baseline, text);
            }
            if (sajda[i]) {
                float h = text.getTextSize();
                canvas.drawRect(x - wordW[i], baseline - h * 1.12f, x, baseline - h * 1.07f, text);
            }
            if (nums.get(i) != null) {
                canvas.drawText(nums.get(i), x - wordW[i] - numGap, baseline, text);
            }
            x -= widths[i] + gap;
        }
    }

    private static final float NUM_GAP = 0.12f;

    /** Couleur d'une regle de tajwid (0 = couleur normale du texte). */
    private int colorOf(char code) {
        return colorOf(code, night);
    }

    static int colorOf(char code, boolean night) {
        switch (code) {
            case 'l': case 's': case 'n': case 'j': case 'q': case 'G': case 'h':
                return night ? 0xFF9A9A9A : 0xFFA2A2A2;        // idgham et lettres non prononcees
            case 'g': case 'i': case 'f': case 'b':
                return night ? 0xFF3DDC6A : 0xFF06A236;        // ikhfa et ghunna
            case 'k':
                return night ? 0xFF6CC4F5 : 0xFF3AA0D0;        // qalqala
            case 't':
                return night ? 0xFF55AEE8 : 0xFF06668A;        // tafkhim
            case '2':
                return night ? 0xFFF0A830 : 0xFFD98A10;        // madd de 2 harakat
            case '3':
                return night ? 0xFFFF8A3D : 0xFFE05A00;        // madd permis : 2, 4 ou 6
            case '4': case '5':
                return night ? 0xFFFF4D7D : 0xFFC8004A;        // madd de 6 harakat
            case '6':
                return night ? 0xFFFF3B3B : 0xFF7A0010;        // madd obligatoire de 6 harakat
            default:
                return 0;
        }
    }

    /**
     * Dessine un mot en colorant chaque lettre selon sa regle. L'alif poignard est une
     * voyelle collee a sa lettre : pour la colorer a part, le mot est dessine deux fois,
     * avec une police sans alif poignard (couleurs des lettres) puis avec une police qui
     * ne contient que lui (couleur de sa propre regle).
     */
    private void drawColored(Canvas canvas, String word, String spec, float x, float baseline,
                             float wordW) {
        boolean dagger = word.indexOf('\u0670') >= 0 && fontNd != null && fontDo != null;
        int n = Math.min(word.length(), spec.length());
        // Android refait la mise en forme a chaque changement de couleur : une coupure entre
        // une lettre et son alif poignard (ou son madd) deplace la marque. La grappe
        // « lettre + marques » qui porte un poignard reste donc toujours d'un seul tenant.
        int[] colors = new int[word.length()];
        for (int i = 0; i < n; i++) colors[i] = colorOf(spec.charAt(i));
        SpannableString layer2 = dagger ? new SpannableString(word) : null;
        int daggerColor = 0;          // couleur commune a tous les poignards du mot
        boolean sameColor = true;
        for (int i = 0; dagger && i < word.length(); i++) {
            if (word.charAt(i) != '\u0670') continue;
            int start = i;
            while (start > 0 && Character.getType(word.charAt(start)) == Character.NON_SPACING_MARK) start--;
            int end = i + 1;
            while (end < word.length()
                    && Character.getType(word.charAt(end)) == Character.NON_SPACING_MARK) end++;
            // couleur du poignard et de son madd (police _do)
            int mark = colors[i];
            for (int k = i + 1; mark == 0 && k < end; k++) mark = colors[k];
            if (mark == 0) mark = text.getColor();
            if (daggerColor == 0) daggerColor = mark;
            else if (daggerColor != mark) sameColor = false;
            layer2.setSpan(new ForegroundColorSpan(mark), start, end,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            // police _nd : toute la grappe prend la couleur de la lettre
            for (int k = start + 1; k < end; k++) colors[k] = colors[start];
        }
        // les signes de pause restent toujours de la couleur du texte
        for (int i = 0; i < word.length(); i++) {
            char c = word.charAt(i);
            if (c >= '\u06D6' && c <= '\u06DC') colors[i] = 0;
        }
        // Une marque (tanwin, madd...) ne doit jamais etre separee de sa lettre par un changement
        // de couleur, sinon Android la pose sur la ligne. Si sa couleur differe de celle de la
        // lettre : on dessine le mot avec la couleur de la marque, puis par-dessus le mot sans
        // cette marque avec la couleur des lettres.
        Typeface face = dagger ? fontNd : null;
        boolean split = false;
        boolean pause = false;
        for (int i = 0, base = 0; i < word.length(); i++) {
            if (i == 0 || Character.getType(word.charAt(i)) != Character.NON_SPACING_MARK) base = i;
            if (isPause(word.charAt(i))) pause = true;
            if (colors[i] != colors[base]) split = true;
        }
        // Un signe de pause est empile au-dessus des autres marques : en retirant celle du
        // dessous, il descendrait et serait dessine deux fois. On le dessine donc une seule
        // fois, avec le mot entier, puis on l'enleve des couches suivantes.
        if (split && pause) {
            drawLayer(canvas, new SpannableString(word), face, null, x, baseline, wordW);
        }
        StringBuilder shown = new StringBuilder();
        StringBuilder over = new StringBuilder();
        int[] under = new int[word.length()];
        int[] overColors = new int[word.length()];
        int s = 0;
        int m = 0;
        int base = 0;
        int baseAt = 0;
        for (int i = 0; i < word.length(); i++) {
            char c = word.charAt(i);
            if (split && isPause(c)) continue;
            if (i == 0 || Character.getType(c) != Character.NON_SPACING_MARK) {
                base = i;
                baseAt = s;
            }
            shown.append(c);
            under[s++] = colors[base];
            if (i > base && colors[i] != colors[base]) {
                for (int k = baseAt; k < s; k++) under[k] = colors[i];
            } else {
                over.append(c);
                overColors[m++] = colors[base];
            }
        }
        drawLayer(canvas, colored(shown.toString(), under), face, null, x, baseline, wordW);
        if (split) {
            drawLayer(canvas, colored(over.toString(), overColors), face, null, x, baseline, wordW);
        }
        if (!dagger) return;
        if (sameColor) {
            // aucun troncon : le poignard garde exactement la place qu'il a sans couleurs
            drawLayer(canvas, new SpannableString(word), fontDo, daggerColor, x, baseline, wordW);
        } else {
            drawLayer(canvas, layer2, fontDo, Integer.valueOf(0), x, baseline, wordW);
        }
    }

    private static boolean isPause(char c) {
        return c >= '\u06D6' && c <= '\u06DC';
    }

    /** Les caracteres voisins de meme couleur forment un seul troncon. */
    private static SpannableString colored(String word, int[] colors) {
        SpannableString s = new SpannableString(word);
        for (int i = 0; i < word.length(); ) {
            int j = i + 1;
            while (j < word.length() && colors[j] == colors[i]) j++;
            if (colors[i] != 0) {
                s.setSpan(new ForegroundColorSpan(colors[i]), i, j,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            i = j;
        }
        return s;
    }

    private void drawLayer(Canvas canvas, SpannableString content, Typeface face,
                           Integer baseColor, float x, float baseline, float wordW) {
        TextPaint paint = new TextPaint(text);
        paint.setTextAlign(Paint.Align.LEFT);
        if (face != null) paint.setTypeface(face);
        if (baseColor != null) paint.setColor(baseColor);          // 0 : transparent
        int width = (int) Math.ceil(wordW) + Math.round(paint.getTextSize());
        StaticLayout layout = new StaticLayout(content, paint, width,
                Layout.Alignment.ALIGN_NORMAL, 1f, 0f, false);
        canvas.save();
        canvas.translate(x - width, baseline - layout.getLineBaseline(0));
        layout.draw(canvas);
        canvas.restore();
    }

    private float measure(String[] words, List<String> nums, float[] wordW, float[] numW,
                          float[] widths) {
        float total = 0;
        float pause = text.getTextSize() * 0.45f;
        float numGap = text.getTextSize() * NUM_GAP;
        for (int i = 0; i < words.length; i++) {
            wordW[i] = text.measureText(words[i]);
            numW[i] = nums.get(i) == null ? 0 : text.measureText(nums.get(i));
            widths[i] = wordW[i] + (nums.get(i) == null ? 0 : numGap + numW[i]);
            // espace supplementaire apres un signe de pause (sauf en fin de ligne)
            if (i < words.length - 1 && hasPause(words[i])) widths[i] += pause;
            total += widths[i];
        }
        return total;
    }

    private static boolean isNumber(String word) {
        if (word.isEmpty()) return false;
        for (int i = 0; i < word.length(); i++) {
            char c = word.charAt(i);
            boolean digit = (c >= '\u0660' && c <= '\u0669') || (c >= '\u06F0' && c <= '\u06F9');
            if (!digit) return false;
        }
        return true;
    }

    private static boolean hasPause(String word) {
        for (int i = 0; i < word.length(); i++) {
            char c = word.charAt(i);
            if (c >= '\u06D6' && c <= '\u06DC') return true;
        }
        return false;
    }
}
