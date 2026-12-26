package git.artdeell.mojo.input.buttons;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

import androidx.core.graphics.PathParser;

import git.artdeell.mojo.input.ControlData;

/** Standart boshqaruv tugmalari uchun ikonkalar (24x24 katak) */
final class ControlIcons {
    private static final Paint FILL = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint LINE = new Paint(Paint.ANTI_ALIAS_FLAG);
    static {
        LINE.setStyle(Paint.Style.STROKE);
        LINE.setStrokeWidth(2f);
        LINE.setStrokeCap(Paint.Cap.ROUND);
        LINE.setStrokeJoin(Paint.Join.ROUND);
    }

    static Path get(String name) {
        String d;
        switch (name) {
            case "▲": d = "M5 15L12 8L19 15"; break;
            case "▼": d = "M5 9L12 16L19 9"; break;
            case "◀": d = "M15 5L8 12L15 19"; break;
            case "▶": d = "M9 5L16 12L9 19"; break;
            case "↖": d = "M16 16L8 8M8 15V8H15"; break;
            case "↗": d = "M8 16L16 8M9 8H16V15"; break;
            case "↙": d = "M16 8L8 16M8 9V16H15"; break;
            case "↘": d = "M8 8L16 16M16 9V16H9"; break;
            case "Sprint": d = "M5 6L11 12L5 18M13 6L19 12L13 18"; break;
            // sakrash
            case "⬛": d = "M6 11L12 5L18 11M6 17L12 11L18 17M6 21H18"; break;
            // yashirinish (sneak)
            case "◇": d = "M6 4L12 10L18 4M6 10L12 16L18 10M4 20H20"; break;
            // inventar (sumka)
            case "Inv": d = "M5 8H19V21H5ZM9 8V5Q9 3 12 3Q15 3 15 5V8M5 13H19M12 11V15"; break;
            // qilich: urish
            case "PRI": d = "M20 4L20 8L10 18L6 14L16 4ZM4 12L12 20M7 17L3 21"; break;
            // blok: qo'yish
            case "SEC": d = "M12 3L20 7.5V16.5L12 21L4 16.5V7.5ZM4 7.5L12 12L20 7.5M12 12V21"; break;
            case "Chat": d = "M4 4H20V16H10L5 20V16H4ZM8 10H8.1M12 10H12.1M16 10H16.1"; break;
            case "Keyboard": d = "M2 6H22V18H2ZM6 10H6.1M10 10H10.1M14 10H14.1M18 10H18.1M8 14H16"; break;
            case "Mouse": d = "M6 9Q6 3 12 3Q18 3 18 9V15Q18 21 12 21Q6 21 6 15ZM12 3V10M6 10H18"; break;
            // ko'z: interfeysni yashirish
            case "GUI": d = "M2 12Q12 1 22 12Q12 23 2 12ZM9 12Q9 9 12 9Q15 9 15 12Q15 15 12 15Q9 15 9 12Z"; break;
            case "Debug": d = "M8 9Q12 5 16 9V16Q12 22 8 16ZM12 10V19M4 8L8 11M20 8L16 11M3 14H8M16 14H21M4 20L8 17M20 20L16 17M9 4L11 7M15 4L13 7"; break;
            // o'yinchilar ro'yxati
            case "Tab": d = "M4 6H4.1M9 6H20M4 12H4.1M9 12H20M4 18H4.1M9 18H20"; break;
            // kamera: 3-shaxs
            case "3rd": d = "M3 7H16V18H3ZM16 11L21 8V17L16 14M7 12.5H12"; break;
            case "Menu": d = "M4 6H4.1M9 6H20M4 12H4.1M9 12H20M4 18H4.1M9 18H20"; break;
            // boshqaruv sozlamalari va launcher menyusi
            case "Launcher": d = "M4 7H9M15 7H20M9 4V10H15V4ZM4 17H13M19 17H20M13 14V20H19V14Z"; break;
            default: return null;
        }
        return PathParser.createPathFromPathData(d);
    }

    /** Corner radii for joined groups: top-left, top-right, bottom-right, bottom-left */
    private static float[] joinedCorners(String name, float r) {
        switch (name) {
            case "↖": return new float[]{r, r, 0, 0, 0, 0, 0, 0};
            case "↗": return new float[]{0, 0, r, r, 0, 0, 0, 0};
            case "↘": return new float[]{0, 0, 0, 0, r, r, 0, 0};
            case "↙": return new float[]{0, 0, 0, 0, 0, 0, r, r};
            case "Debug": return new float[]{r, r, 0, 0, 0, 0, r, r};
            case "GUI": return new float[]{0, 0, r, r, r, r, 0, 0};
            case "▲":
            case "▼":
            case "◀":
            case "▶":
            case "◇":
            case "Chat":
            case "Keyboard":
            case "Tab":
            case "3rd": return new float[8];
            default: return null;
        }
    }

    static void draw(Canvas c, ControlData data, Path icon, int w, int h, float radius, float stroke, boolean pressed) {
        float min = Math.min(w, h);
        FILL.setColor(pressed ? 0xCC7CB342 : data.bgColor);
        float[] corners = data.cornerRadius == 0 ? joinedCorners(data.name, min * 0.28f) : null;
        if (corners == null) {
            corners = new float[]{radius, radius, radius, radius, radius, radius, radius, radius};
        }
        float inset = stroke / 2f;
        Path shape = new Path();
        shape.addRoundRect(inset, inset, w - inset, h - inset, corners, Path.Direction.CW);
        c.drawPath(shape, FILL);
        if (stroke > 0) {
            // Layouts saved earlier still carry the neon outline
            boolean neon = (data.strokeColor & 0x00FFFFFF) == 0x9BFF0A;
            LINE.setColor(neon ? (data.strokeColor & 0xFF000000) | 0x7CB342 : data.strokeColor);
            LINE.setStrokeWidth(stroke);
            c.drawPath(shape, LINE);
        }

        float scale = min * 0.54f / 24f;
        c.save();
        c.translate((w - 24 * scale) / 2f, (h - 24 * scale) / 2f);
        c.scale(scale, scale);
        LINE.setStrokeWidth(2f);
        LINE.setColor(pressed ? 0xFF0E1400 : 0xFFFFFFFF);
        c.drawPath(icon, LINE);
        c.restore();
    }
}
