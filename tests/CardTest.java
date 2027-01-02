package kr.aac.board;

import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;

public class CardTest {
    private static final Path ASSETS = Paths.get("src/main/assets");

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static void checkImage(Cards.Card card, String style, Set<Path> expected) throws IOException {
        Path path = ASSETS.resolve(card.asset(style));
        check(expected.add(path), "Duplicate " + path);
        BufferedImage image = ImageIO.read(path.toFile());
        check(image != null && image.getWidth() == 256 && image.getHeight() == 256, path.toString());
    }

    private static void checkLongLists() throws IOException {
        StringBuilder data = new StringBuilder("id\tarea\temoji\tlabel\n");
        for (int a = 1; a <= 30; a++) {
            data.append(a+"\t"+a+"\t★\t영역 "+a+"\n");
            for (int i = 0; i < 40; i++)
                data.append((a*100+i)+"\t"+a+"\t★\t카드 "+i+"\n");
        }
        Cards board = new Cards(new ByteArrayInputStream(data.toString().getBytes(StandardCharsets.UTF_8)));
        check(board.visible().size() == 30 && board.tap(29) == null,"Long area list");
        check(board.visible().size() == 40 && "카드 39 ".equals(board.tap(39)),"Long card list");
    }

    private static void testCustom() throws IOException {
        Cards data=new Cards(Files.newInputStream(ASSETS.resolve("cards.tsv")));
        Cards.Card group=new Cards.Card(new String[]{"u_group","","☆","분류"});
        Cards.Card word=new Cards.Card(new String[]{"u_word","","☆","짧은 이름"});
        word.personal=true;
        word.phrase="";
        data.bank.children.add(word);
        check(data.visible().size()==12 && !data.visible().contains(data.bank),"Private shelf leaked");
        data.deck=Collections.singletonList(word);
        check(data.tap(0)==null,"An empty private card must not insert a label");
        word.phrase="여러 낱말로 만든 문장";
        check((word.phrase+" ").equals(data.tap(0)),"Custom deck phrase");
        data.deck=null;
        data.bank.children.remove(word);
        group.children.add(word);
        data.areas.add(group);
        Collections.swap(data.areas,0,data.areas.size()-1);
        check(data.tap(0)==null && (word.phrase+" ").equals(data.tap(0)),"Custom group phrase");
        System.out.println("Custom phrases, shelf isolation and blank private card OK");
    }

    public static void main(String[] args) throws IOException {
        Cards board = new Cards(Files.newInputStream(ASSETS.resolve("cards.tsv")));
        Set<Path> expected = new HashSet<>();
        for (String style : new String[]{Cards.DRAWING, Cards.PHOTO}) {
            int count = 0;
            for (int a = 0; a < board.areas.size(); a++) {
                Cards.Card parent = board.areas.get(a);
                checkImage(parent,style,expected);
                for (int i = 0; i < parent.children.size(); i++) {
                    check(board.tap(a)==null && board.area==parent,"Area navigation");
                    Cards.Card card = parent.children.get(i);
                    check(board.visible().get(i)==card,"Card selection");
                    checkImage(card,style,expected);
                    check((card.label+" ").equals(board.tap(i)) && board.area==null, card.id);
                    count++;
                }
            }
            try (var files=Files.list(ASSETS.resolve(style))) {
                files.forEach(file -> check(expected.contains(file),"Orphan asset " + file));
            }
            System.out.println(style + ": " + board.areas.size() + " areas, " + count + " input cards");
        }
        board.tap(1);
        check("물 ".equals(board.tap(0)),"음식 → 물");
        board.tap(9);
        check("쉬는 시간 ".equals(board.tap(4)),"학교 → 쉬는 시간");
        board.deck = new java.util.ArrayList<>();
        for (Cards.Card area : board.areas) board.deck.addAll(area.children);
        java.util.Collections.reverse(board.deck);
        for (int i=0; i<board.deck.size(); i++) {
            Cards.Card card=board.deck.get(i);
            check(board.visible().get(i)==card && (card.label+" ").equals(board.tap(i))
                    && board.area==null,"One step "+card.id);
        }
        board.deck=java.util.Collections.singletonList(board.areas.get(1).children.get(0));
        check("물 ".equals(board.tap(0)) && "물 ".equals(board.tap(0)), "Single card");
        board.deck=null;
        check(board.tap(1)==null && "물 ".equals(board.tap(0)), "Two steps restored");
        System.out.println("One step: reversed order, repeated single card and restore OK");
        checkLongLists();
        testCustom();
        System.out.println(expected.size() + " images OK, long lists OK");
    }
}
