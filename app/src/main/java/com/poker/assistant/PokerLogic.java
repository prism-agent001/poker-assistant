package com.poker.assistant;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class PokerLogic {

    public static class Card {
        public int value; // 2-14 (14=Ace)
        public int suit;  // 0=spade, 1=heart, 2=diamond, 3=club

        public Card(int value, int suit) {
            this.value = value;
            this.suit = suit;
        }
    }

    public static class Result {
        public String action;      // FOLD / CALL / RAISE
        public int confidence;     // 0-100%
        public String handName;    // nama kombinasi
        public String reason;      // alasan

        public Result(String action, int confidence, String handName, String reason) {
            this.action = action;
            this.confidence = confidence;
            this.handName = handName;
            this.reason = reason;
        }
    }

    public static Result analyze(List<Card> holeCards, List<Card> communityCards, int numPlayers) {
        List<Card> all = new ArrayList<>();
        all.addAll(holeCards);
        all.addAll(communityCards);

        int handStrength = evaluateHand(all);
        String handName = getHandName(handStrength);

        // Hitung win probability berdasarkan hand strength + jumlah lawan
        double winProb = calculateWinProbability(handStrength, numPlayers, communityCards.size());

        String action;
        int confidence = (int)(winProb * 100);

        if (winProb >= 0.65) {
            action = "RAISE";
        } else if (winProb >= 0.40) {
            action = "CALL";
        } else {
            action = "FOLD";
        }

        String reason = buildReason(holeCards, communityCards, handName, winProb, numPlayers);

        return new Result(action, confidence, handName, reason);
    }

    private static int evaluateHand(List<Card> cards) {
        if (cards.size() < 2) return 0;

        boolean flush = isFlush(cards);
        boolean straight = isStraight(cards);

        int[] counts = new int[15];
        for (Card c : cards) counts[c.value]++;

        int pairs = 0, threes = 0, fours = 0;
        for (int i = 2; i <= 14; i++) {
            if (counts[i] == 2) pairs++;
            if (counts[i] == 3) threes++;
            if (counts[i] == 4) fours++;
        }

        if (flush && straight) return 8; // Straight Flush
        if (fours > 0) return 7;         // Four of a Kind
        if (threes > 0 && pairs > 0) return 6; // Full House
        if (flush) return 5;
        if (straight) return 4;
        if (threes > 0) return 3;        // Three of a Kind
        if (pairs >= 2) return 2;        // Two Pair
        if (pairs == 1) return 1;        // One Pair
        return 0;                        // High Card
    }

    private static boolean isFlush(List<Card> cards) {
        int[] suitCount = new int[4];
        for (Card c : cards) suitCount[c.suit]++;
        for (int s : suitCount) if (s >= 5) return true;
        return false;
    }

    private static boolean isStraight(List<Card> cards) {
        boolean[] vals = new boolean[15];
        for (Card c : cards) vals[c.value] = true;
        if (vals[14]) vals[1] = true;
        int consecutive = 0;
        for (int i = 1; i <= 14; i++) {
            if (vals[i]) { consecutive++; if (consecutive >= 5) return true; }
            else consecutive = 0;
        }
        return false;
    }

    private static String getHandName(int strength) {
        String[] names = {"High Card", "One Pair", "Two Pair", "Three of a Kind",
                "Straight", "Flush", "Full House", "Four of a Kind", "Straight Flush"};
        return names[Math.min(strength, 8)];
    }

    private static double calculateWinProbability(int handStrength, int numPlayers, int communityCount) {
        // Base probability dari hand strength
        double[] baseProb = {0.17, 0.35, 0.50, 0.62, 0.70, 0.78, 0.85, 0.93, 0.97};
        double prob = baseProb[Math.min(handStrength, 8)];

        // Kurangi berdasarkan jumlah lawan
        prob = prob / (1 + (numPlayers - 1) * 0.15);

        // Boost kalau community cards belum banyak (masih bisa improve)
        if (communityCount == 0) prob *= 1.1; // preflop
        if (communityCount == 3) prob *= 1.05; // flop

        return Math.min(Math.max(prob, 0.05), 0.98);
    }

    private static String buildReason(List<Card> hole, List<Card> community, 
                                       String handName, double winProb, int players) {
        StringBuilder sb = new StringBuilder();
        sb.append(handName);
        sb.append(" | Win: ").append((int)(winProb*100)).append("%");
        sb.append(" | ").append(players).append(" players");
        if (community.isEmpty()) sb.append(" | Preflop");
        else if (community.size() == 3) sb.append(" | Flop");
        else if (community.size() == 4) sb.append(" | Turn");
        else sb.append(" | River");
        return sb.toString();
    }
}
