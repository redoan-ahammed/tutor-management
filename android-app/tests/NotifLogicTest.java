import com.redoan.tutormanagement.NotifScheduler;
import org.json.JSONObject;
import java.util.Calendar;
public class NotifLogicTest {
    static int pass=0, fail=0;
    static void eq(String name, Object a, Object b){
        if (String.valueOf(a).equals(String.valueOf(b))) {pass++; System.out.println("PASS "+name);}
        else {fail++; System.out.println("FAIL "+name+" got="+a+" want="+b);}
    }
    static long at(int y,int mo,int d,int h,int mi){
        Calendar c=Calendar.getInstance(); c.set(y,mo-1,d,h,mi,0); c.set(Calendar.MILLISECOND,0);
        return c.getTimeInMillis();
    }
    public static void main(String[] x) throws Exception {
        // defaults: missing keys = ON, site defaults 00:05 / 22:00
        JSONObject empty=new JSONObject("{}");
        eq("missing notifEnabled on", NotifScheduler.settingOn(empty,"notifEnabled"), true);
        eq("missing morning on", NotifScheduler.settingOn(empty,"notifMorning"), true);
        eq("null settings on", NotifScheduler.settingOn(null,"notifEvening"), true);
        eq("explicit off", NotifScheduler.settingOn(new JSONObject("{\"notifEnabled\":false}"),"notifEnabled"), false);
        eq("default morning time", NotifScheduler.settingTime(empty,"notifMorningTime","00:05"), "00:05");
        eq("default evening time", NotifScheduler.settingTime(empty,"notifEveningTime","22:00"), "22:00");
        eq("empty time -> default", NotifScheduler.settingTime(new JSONObject("{\"notifMorningTime\":\"\"}"),"notifMorningTime","00:05"), "00:05");
        eq("bad time -> default", NotifScheduler.settingTime(new JSONObject("{\"notifEveningTime\":\"99:99\"}"),"notifEveningTime","22:00"), "22:00");
        eq("kept time", NotifScheduler.settingTime(new JSONObject("{\"notifMorningTime\":\"07:30\"}"),"notifMorningTime","00:05"), "07:30");
        // nextDaily: 2027-01-01 is Friday
        eq("morning later today", NotifScheduler.nextDailyAt("07:30", at(2027,1,1,6,0),"00:05"), at(2027,1,1,7,30));
        eq("morning past -> tomorrow", NotifScheduler.nextDailyAt("00:05", at(2027,1,1,6,0),"00:05"), at(2027,1,2,0,5));
        eq("evening today", NotifScheduler.nextDailyAt("22:00", at(2027,1,1,21,0),"22:00"), at(2027,1,1,22,0));
        eq("exact now -> tomorrow", NotifScheduler.nextDailyAt("22:00", at(2027,1,1,22,0),"22:00"), at(2027,1,2,22,0));
        eq("invalid -> default", NotifScheduler.nextDailyAt("", at(2027,1,1,6,0),"00:05"), at(2027,1,2,0,5));
        // class -10
        eq("class fire", NotifScheduler.classFireAt(at(2027,1,1,7,0), at(2027,1,1,6,0)), at(2027,1,1,6,50));
        eq("class past skipped", NotifScheduler.classFireAt(at(2027,1,1,7,0), at(2027,1,1,6,55)), 0L);
        // Monday payment: Fri 2027-01-01 -> Mon 2027-01-04 10:00; Mon 09:00 -> same day; Mon 11:00 -> next Mon
        eq("monday from friday", NotifScheduler.nextMonday10(at(2027,1,1,12,0)), at(2027,1,4,10,0));
        eq("monday morning", NotifScheduler.nextMonday10(at(2027,1,4,9,0)), at(2027,1,4,10,0));
        eq("monday past -> next", NotifScheduler.nextMonday10(at(2027,1,4,11,0)), at(2027,1,11,10,0));
        // reminder exact parse
        eq("reminder parse", NotifScheduler.parseDateTime("2027-01-05","09:30"), at(2027,1,5,9,30));
        eq("reminder bad date", NotifScheduler.parseDateTime("bad","09:30"), 0L);
        System.out.println(pass+" passed, "+fail+" failed");
        if (fail>0) System.exit(1);
    }
}
