package kr.aac.board;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class Cards {
    static final String DRAWING = "drawing";
    static final String PHOTO = "photo";
    static final String ORIGINAL = "original";

    static final class Card {
        final String id;
        String emoji, label, phrase, art, photo="";
        boolean hidden, archived, personal;
        int preset=-1;
        boolean ready(){return !personal || !phrase.trim().isEmpty();}
        final List<Card> children = new ArrayList<>();

        Card(String[] fields) {
            id = fields[0];
            emoji = fields[2];
            label = fields[3];
            phrase=label; art=id.equals("shelf")?"":id;
        }

        String asset(String style) {
            return style + "/" + art + ".jpg";
        }
    }

    // A private shelf. Never included in the keyboard's areas or word lookup.
    final Card bank=new Card(new String[]{"shelf","","🔒","보관함"});
    final List<Card> areas = new ArrayList<>();
    Card area;
    List<Card> deck;

    // IDs stay with the concept even if rows are reordered or new cards are added.
    Cards(InputStream input) throws IOException {
        Map<String,Card> parents = new LinkedHashMap<>();
        Set<String> ids = new HashSet<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
            if (!"id\tarea\temoji\tlabel".equals(reader.readLine())) throw new IOException("Invalid header");
            String row;
            while ((row = reader.readLine()) != null) {
                String[] f = row.split("\t", -1);
                if (f.length != 4 || !f[0].matches("[0-9]+") || !ids.add(f[0])
                        || f[2].isEmpty() || f[3].trim().isEmpty()) throw new IOException("Invalid card " + row);
                Card card = new Card(f);
                if (f[0].equals(f[1])) parents.put(card.id, card);
                else {
                    Card parent = parents.get(f[1]);
                    if (parent == null) throw new IOException("Unknown area " + f[1]);
                    parent.children.add(card);
                }
            }
        }
        areas.addAll(parents.values());
        if (areas.isEmpty()) throw new IOException("No areas");
        for (Card parent : areas) if (parent.children.isEmpty()) throw new IOException("Empty area " + parent.id);
    }

    List<Card> visible() { return deck!=null ? deck : area == null ? areas : area.children; }

    String tap(int index) {
        Card chosen = visible().get(index);
        if(!chosen.ready())return null;
        if (deck!=null) return chosen.phrase+" ";
        if (area == null) {
            area = chosen;
            return null;
        }
        area = null;
        return chosen.phrase + " ";
    }
}
