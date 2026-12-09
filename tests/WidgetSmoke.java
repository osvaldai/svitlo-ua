package ua.osvald.svitlo;
public class WidgetSmoke {
    public static void main(String[] args){
        test(108,43,TimelineWidget.COMPACT);
        test(160,70,TimelineWidget.COMPACT);
        test(158,200,TimelineWidget.COMPACT);
        test(160,100,TimelineWidget.MEDIUM);
        test(185,173,TimelineWidget.MEDIUM);
        test(184,174,TimelineWidget.EXPANDED);
        test(280,180,TimelineWidget.EXPANDED);
        System.out.println("PASS compact, medium and expanded widget size breakpoints");
    }
    private static void test(float w,float h,int expected){
        int actual=TimelineWidget.variant(w,h);
        if(actual!=expected)throw new AssertionError(w+"x"+h+" expected "+expected+" but got "+actual);
    }
}
