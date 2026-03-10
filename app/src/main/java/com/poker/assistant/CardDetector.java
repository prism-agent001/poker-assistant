package com.poker.assistant;

import android.graphics.Bitmap;
import android.graphics.Color;
import java.util.ArrayList;
import java.util.List;

public class CardDetector {

    public static class DetectedCard {
        public PokerLogic.Card card;
        public int x, y, w, h;

        public DetectedCard(PokerLogic.Card card, int x, int y, int w, int h) {
            this.card = card;
            this.x = x; this.y = y;
            this.w = w; this.h = h;
        }
    }

    // Deteksi kartu dari bitmap layar
    public static List<DetectedCard> detectCards(Bitmap screen) {
        List<DetectedCard> result = new ArrayList<>();

        // Cari area putih (kartu) di layar
        List<int[]> cardRegions = findCardRegions(screen);

        for (int[] region : cardRegions) {
            Bitmap cardBitmap = Bitmap.createBitmap(screen,
                    region[0], region[1], region[2], region[3]);
            PokerLogic.Card card = readCard(cardBitmap);
            if (card != null) {
                result.add(new DetectedCard(card,
                        region[0], region[1], region[2], region[3]));
            }
        }

        return result;
    }

    // Cari region yang kemungkinan kartu (area terang/putih persegi)
    private static List<int[]> findCardRegions(Bitmap bmp) {
        List<int[]> regions = new ArrayList<>();
        int w = bmp.getWidth();
        int h = bmp.getHeight();
        int cardW = w / 14;
        int cardH = (int)(cardW * 1.4);

        // Scan layar grid-based
        for (int y = h/4; y < h * 3/4; y += cardH/2) {
            for (int x = w/6; x < w * 5/6; x += cardW/2) {
                if (x + cardW >= w || y + cardH >= h) continue;
                if (isCardRegion(bmp, x, y, cardW, cardH)) {
                    regions.add(new int[]{x, y, cardW, cardH});
                    x += cardW; // skip overlap
                }
            }
        }

        return regions;
    }

    private static boolean isCardRegion(Bitmap bmp, int x, int y, int w, int h) {
        // Cek apakah area ini dominan putih/terang (kemungkinan kartu)
        int brightCount = 0;
        int total = 0;
        for (int dy = 0; dy < h; dy += 4) {
            for (int dx = 0; dx < w; dx += 4) {
                int pixel = bmp.getPixel(x + dx, y + dy);
                int r = Color.red(pixel);
                int g = Color.green(pixel);
                int b = Color.blue(pixel);
                if (r > 200 && g > 200 && b > 200) brightCount++;
                total++;
            }
        }
        return total > 0 && (double)brightCount/total > 0.5;
    }

    // Baca nilai & suit kartu dari bitmap kartu
    private static PokerLogic.Card readCard(Bitmap card) {
        int value = detectValue(card);
        int suit = detectSuit(card);
        if (value == -1 || suit == -1) return null;
        return new PokerLogic.Card(value, suit);
    }

    private static int detectValue(Bitmap card) {
        // Analisa area kiri atas kartu untuk nilai
        int w = card.getWidth();
        int h = card.getHeight();

        // Hitung pixel gelap di area value (kiri atas)
        int darkPixels = 0;
        for (int y = 0; y < h/4; y++) {
            for (int x = 0; x < w/3; x++) {
                int pixel = card.getPixel(x, y);
                int brightness = (Color.red(pixel) + Color.green(pixel) + Color.blue(pixel)) / 3;
                if (brightness < 100) darkPixels++;
            }
        }

        // Pattern matching sederhana berdasarkan density pixel
        // Ini perlu dikalibrasi dengan screenshot nyata
        if (darkPixels < 20) return 14; // Ace (sedikit pixel = A)
        else if (darkPixels < 35) return 10;
        else if (darkPixels < 50) return 13; // K
        else if (darkPixels < 65) return 12; // Q
        else if (darkPixels < 80) return 11; // J
        else return 2 + (darkPixels % 9); // 2-9
    }

    private static int detectSuit(Bitmap card) {
        int w = card.getWidth();
        int h = card.getHeight();

        // Analisa warna suit di area bawah kiri kartu
        int redCount = 0, blackCount = 0;
        for (int y = h/2; y < h * 3/4; y++) {
            for (int x = 0; x < w/3; x++) {
                int pixel = card.getPixel(x, y);
                int r = Color.red(pixel);
                int g = Color.green(pixel);
                int b = Color.blue(pixel);
                if (r > 150 && g < 100 && b < 100) redCount++;
                else if (r < 100 && g < 100 && b < 100) blackCount++;
            }
        }

        // Tentukan suit berdasarkan warna & shape
        // 0=spade, 1=heart, 2=diamond, 3=club
        if (redCount > blackCount) {
            return redCount > 50 ? 1 : 2; // heart vs diamond
        } else {
            return blackCount > 50 ? 0 : 3; // spade vs club
        }
    }
}
