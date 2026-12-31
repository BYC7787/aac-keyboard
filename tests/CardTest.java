package kr.aac.board;

public class CardTest {
    public static void main(String[] args) {
        Cards board = new Cards();
        int count = 0;
        for (int a = 0; a < Cards.groups.length; a++) {
            for (int i = 1; i < Cards.groups[a].length; i++) {
                if (board.tap(a) != null || board.size() != Cards.groups[a].length - 1)
                    throw new AssertionError("Area navigation");
                String expected = Cards.groups[a][i].split(" ",2)[1] + " ";
                if (!expected.equals(board.tap(i-1)) || board.area != -1)
                    throw new AssertionError(expected);
                count++;
            }
        }
        board.tap(1);
        if (!"물 ".equals(board.tap(0))) throw new AssertionError("음식 → 물");
        board.tap(9);
        if (!"쉬는 시간 ".equals(board.tap(4))) throw new AssertionError("학교 → 쉬는 시간");
        System.out.println(board.size() + " areas, " + count + " cards passed");
    }
}
