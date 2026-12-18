package com.benaderh.qhw;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/** Lecture de la base quran.sqlite (table lines). */
final class QuranDb {
    /** A augmenter chaque fois que quran.sqlite change dans les assets. */
    private static final int VERSION = 13;

    static final class Line {
        final String type;
        final String text;
        /** Un caractere par lettre du texte : code de la regle de tajwid, '.' si aucune. Peut etre null. */
        final String spec;
        Line(String type, String text, String spec) {
            this.type = type;
            this.text = text;
            this.spec = spec;
        }
    }

    static final class Sura {
        final String name;
        final int page;
        Sura(String name, int page) { this.name = name; this.page = page; }
    }

    private final SQLiteDatabase db;

    QuranDb(Context context) throws IOException {
        File file = new File(context.getFilesDir(), "quran_v" + VERSION + ".sqlite");
        if (!file.exists()) {
            File tmp = new File(file.getPath() + ".tmp");
            try (InputStream in = context.getAssets().open("quran.sqlite");
                 OutputStream out = new FileOutputStream(tmp)) {
                byte[] buffer = new byte[65536];
                int n;
                while ((n = in.read(buffer)) > 0) out.write(buffer, 0, n);
            }
            if (!tmp.renameTo(file)) throw new IOException("copie de la base impossible");
        }
        db = SQLiteDatabase.openDatabase(file.getPath(), null, SQLiteDatabase.OPEN_READONLY);
    }

    List<Line> page(String riwaya, int page) {
        List<Line> lines = new ArrayList<>();
        try (Cursor c = db.rawQuery(
                "SELECT l.type, l.text, t.spec FROM lines l LEFT JOIN tajweed t "
                        + "ON t.riwaya=l.riwaya AND t.page=l.page AND t.line=l.line "
                        + "WHERE l.riwaya=? AND l.page=? ORDER BY l.line",
                new String[]{riwaya, String.valueOf(page)})) {
            while (c.moveToNext()) lines.add(new Line(c.getString(0), c.getString(1), c.getString(2)));
        }
        return lines;
    }

    List<Sura> suras(String riwaya) {
        List<Sura> suras = new ArrayList<>();
        try (Cursor c = db.rawQuery(
                "SELECT text, page FROM lines WHERE riwaya=? AND type='sura' ORDER BY sura",
                new String[]{riwaya})) {
            while (c.moveToNext()) suras.add(new Sura(c.getString(0), c.getInt(1)));
        }
        return suras;
    }
}
