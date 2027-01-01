package kr.aac.board;

import java.util.ArrayDeque;

/** One process-wide window across editors. Keep only timestamps and the last card ID. */
final class SendLimit {
    private final ArrayDeque<Long> attempts = new ArrayDeque<>();
    private String last;
    private int streak;
    private long until;

    int seconds(long now) {
        return (int)Math.max(0,(until-now+999)/1000);
    }

    boolean allow(String id,long now,int same,int total,int pause) {
        if(now<until)return false;
        while(!attempts.isEmpty() && now-attempts.peekFirst()>=10000)attempts.removeFirst();
        attempts.addLast(now);
        streak=id.equals(last)?streak+1:1;
        last=id;
        if(streak<same && attempts.size()<total)return true;
        attempts.clear();
        last=null;
        streak=0;
        until=now+pause*1000L;
        return false;
    }
}
