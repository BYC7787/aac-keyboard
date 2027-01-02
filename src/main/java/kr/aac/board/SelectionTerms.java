package kr.aac.board;

/** Vocabulary for teachers. The labels never change input preferences. */
final class SelectionTerms {
    static final String DIRECT="(직접 선택 방법)", INDIRECT="(간접 선택 방법)";
    static final String AUTO="(자동 스캐닝)", STEP="(단계별 스캐닝)";
    static final String MATRIX="(행렬 스캐닝)", GROUP="(집단-항목 스캐닝)";
    static final String TIME="(시간 활성화 전략)", RELEASE="(해제 활성화 전략)";

    static String method(int method){
        switch(method){
            case 0:return DIRECT;
            case 1:return AUTO;
            case 2:return STEP;
            case 3:return RELEASE;
            default:return "";
        }
    }
    static String example(int topic){
        switch(topic){
            case 0: case 12: case 31:return AUTO;
            case 2: case 20: case 32:return STEP;
            case 3:return MATRIX;
            case 5: case 15: case 22:return RELEASE;
            case 10: case 29:return TIME;
            case 13: case 30:return DIRECT;
            default:return "";
        }
    }
    static String explain(String info,String term){
        return term.isEmpty()?info:info+"\n"+term;
    }
}
