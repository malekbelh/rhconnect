package com.rhconnect.util;

/** DÉMONSTRATION, NE PAS FUSIONNER : code sans test, pour prouver que le Quality Gate bloque. */
public final class DemoQualityGate {

    private DemoQualityGate() {
    }

    public static int score(int experience, int competences, boolean certifie) {
        int score = 0;
        if (experience > 5) {
            score += 40;
        } else if (experience > 2) {
            score += 20;
        }
        if (competences > 10) {
            score += 40;
        } else if (competences > 4) {
            score += 20;
        }
        if (certifie) {
            score += 20;
        }
        return score;
    }

    public static String niveau(int score) {
        if (score >= 80) {
            return "EXPERT";
        }
        if (score >= 40) {
            return "CONFIRME";
        }
        return "DEBUTANT";
    }
}
