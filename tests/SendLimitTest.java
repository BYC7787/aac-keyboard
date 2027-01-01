package kr.aac.board;

public final class SendLimitTest {
    private static void check(boolean value){
        if(!value)throw new AssertionError();
    }
    public static void main(String[] args){
        SendLimit limit=new SendLimit();
        check(limit.allow("14",0,3,6,30));
        check(limit.allow("14",11000,3,6,30));
        check(!limit.allow("14",22000,3,6,30));
        check(limit.seconds(22000)==30 && limit.seconds(51999)==1);
        check(!limit.allow("52",51999,3,6,30));
        check(limit.allow("52",52000,3,6,30));
        for(int i=1;i<5;i++)check(limit.allow(""+i,52000+i,3,6,30));
        check(!limit.allow("14",61999,3,6,30));
        check(limit.seconds(91999)==0);
        for(int i=0;i<5;i++)check(limit.allow(""+i,92000+i,3,6,30));
        check(limit.allow("14",102000,3,6,30));
        check(!limit.allow("14",102001,2,10,10));
        check(limit.seconds(102001)==10);
        check(limit.allow("14",112001,2,4,10));
        check(limit.allow("52",112002,2,4,10));
        check(limit.allow("14",112003,2,4,10));
        check(!limit.allow("52",112004,2,4,10));
        System.out.println("PASS 3/6, 9999/10000 ms, 29999/30000 ms, custom 2/4 and 10s");
    }
}
