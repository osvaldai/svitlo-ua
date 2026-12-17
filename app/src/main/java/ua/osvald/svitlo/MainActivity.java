package ua.osvald.svitlo;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.text.Normalizer;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
    static final String STUDIO_URL="https://osvald-studio.com/";
    private int BG=0xff10191d,CARD=0xff1c292f,WHITE=0xffeff7f6,MUTED=0xffadc1cd,MINT=0xffaaf0cf;
    private boolean light=false;
    private String pickRegion="mk",pickRegionLabel="Миколаївська область";
    private EditText alias;
    private ScrollView scroller;
    private boolean preservePosition=false, expandIntervals=false;
    final ExecutorService work=Executors.newFixedThreadPool(2);
    LinearLayout root;
    int formVersion=0;
    boolean refreshing=false,settingAddress=false;
    boolean tomorrow=false;
    boolean revealSelection=false;
    boolean revealDay=false;
    int revealRowsFrom=-1;
    final Handler clock=new Handler(Looper.getMainLooper());
    final Runnable redraw=new Runnable(){public void run(){if(!settingAddress&&!refreshing){preservePosition=true;dashboard();}clock.postDelayed(this,60_000);}};
    int dp(float f){return Math.round(f*getResources().getDisplayMetrics().density);}
    TextView label(String s,int size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);
        if(bold)t.setTypeface(android.graphics.Typeface.DEFAULT,Typeface.BOLD);
        return t;
    }
    GradientDrawable shape(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    /** Native ripple on the control's own rounded shape: the press is acknowledged on the first frame. */
    android.graphics.drawable.Drawable pressable(android.graphics.drawable.Drawable content,int radius){
        return new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(light?0x1f18273a:0x2effffff),content,content==null?shape(0xffffffff,radius):null);
    }
    /** Disabled controls read as disabled instead of keeping the enabled colour. */
    android.content.res.ColorStateList enabledText(int color){
        return new android.content.res.ColorStateList(new int[][]{{-android.R.attr.state_enabled},{}},new int[]{(MUTED&0x00ffffff)|0x99000000,color});
    }
    void heading(TextView t){if(Build.VERSION.SDK_INT>=28)t.setAccessibilityHeading(true);}
    void add(LinearLayout host,View v,int top){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(top);host.addView(v,p);}
    LinearLayout panel(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setPadding(dp(16),dp(14),dp(16),dp(14));l.setBackground(shape(CARD,24));return l;}
    void base(){
        final int oldY=preservePosition&&scroller!=null?scroller.getScrollY():0;preservePosition=false;
        ScrollView s=new ScrollView(this);scroller=s;s.setFillViewport(true);s.setBackgroundColor(BG);
        root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(16),dp(10),dp(16),dp(18));s.addView(root);setContentView(s);if(oldY>0)s.post(()->s.scrollTo(0,oldY));
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);getWindow().getDecorView().setSystemUiVisibility(light?View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR:0);
        if(settingAddress)add(root,label("⚡  СВІТЛО",13,MINT,true),0);
    }
    Button button(LinearLayout parent,String s,int top,Runnable action){
        Button b=new Button(this);b.setAllCaps(false);b.setText(s);b.setTextSize(15);b.setTextColor(enabledText(WHITE));b.setTypeface(Typeface.DEFAULT,Typeface.BOLD);b.setBackground(pressable(shape(light?0xffe5ebf2:0xff253745,16),16));b.setMinHeight(dp(48));b.setMinimumHeight(dp(48));b.setOnClickListener(v->action.run());add(parent,b,top+4);return b;
    }
    void small(LinearLayout host,String s,int top){add(host,label(s,13,MUTED,false),top);}
    @Override public void onUserInteraction() {
        super.onUserInteraction();
        NativeReview.afterInteraction(this);
    }

    @Override public void onCreate(Bundle state){
        super.onCreate(state); NativeReview.observe(this);
        light=(getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)!=android.content.res.Configuration.UI_MODE_NIGHT_YES;
        if(light){BG=0xfff2f5f9;CARD=0xffffffff;WHITE=0xff18273a;MUTED=0xff566a7f;MINT=0xff12634f;}
        String start=getIntent().getStringExtra("profile");if(start!=null)Profiles.select(this,start);
        Alerts.channel(this);
        if(Data.p(this).getString("queue","").isEmpty()){address();return;}
        dashboard();sync();
    }
    @Override public void onResume(){super.onResume();clock.postDelayed(redraw,60_000);if(!settingAddress)Alerts.replan(this);}
    @Override public void onPause(){clock.removeCallbacks(redraw);super.onPause();}
    @Override public void onDestroy(){work.shutdownNow();super.onDestroy();}
    void sync(){
        if(refreshing)return;refreshing=true;dashboard();
        SyncJob.ensure(this);
        String selected=Profiles.selected(this);
        work.submit(()->{Exception error=null;try{Data.refresh(getApplicationContext(),selected);}catch(Exception e){error=e;}
            final Exception result=error;
            runOnUiThread(()->{if(isFinishing()||isDestroyed())return;refreshing=false;if(!settingAddress){dashboard();if(result!=null)Toast.makeText(this,"Не вдалося оновити графік. Перевір з’єднання й спробуй ще раз.",Toast.LENGTH_LONG).show();}});
        });
    }
    private TextView flat(String title,int size,int color,boolean bold){
        TextView t=label(title,size,color,bold);t.setSingleLine(true);t.setEllipsize(android.text.TextUtils.TruncateAt.END);t.setIncludeFontPadding(false);return t;
    }
    private LinearLayout row(){
        LinearLayout r=new LinearLayout(this);r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);return r;
    }
    private void grow(LinearLayout r,View v){r.addView(v,new LinearLayout.LayoutParams(0,-2,1));}
    private void sep(LinearLayout r,int w){View x=new View(this);r.addView(x,new LinearLayout.LayoutParams(dp(w),1));}
    private TextView action(String t,String description,Runnable handler){
        TextView v=flat(t,15,MINT,true);v.setGravity(Gravity.CENTER);v.setPadding(dp(10),0,dp(10),0);
        v.setTextColor(enabledText(MINT));
        v.setMinHeight(dp(48));v.setMinWidth(dp(48));v.setBackground(pressable(shape(light?0xffe5ebf2:0xff253745,14),14));
        v.setContentDescription(description);v.setOnClickListener(w->handler.run());return v;
    }
    private LinearLayout card(){
        LinearLayout l=panel();l.setPadding(dp(12),dp(10),dp(12),dp(10));l.setBackground(shape(CARD,20));return l;
    }
    private void chip(LinearLayout chips,String name,boolean active,Runnable select){
        TextView x=flat(name,13,active?(light?0xffffffff:BG):WHITE,true);
        // 48 dp touch target; the drawn pill stays 40 dp tall.
        x.setMaxWidth(dp(125));x.setMinHeight(dp(48));x.setGravity(Gravity.CENTER_VERTICAL);
        x.setBackground(new android.graphics.drawable.InsetDrawable(pressable(shape(active?MINT:CARD,22),22),0,dp(4),0,dp(4)));
        // After setBackground: an InsetDrawable background would otherwise replace this padding.
        x.setPadding(dp(11),0,dp(11),0);
        x.setContentDescription(name);x.setSelected(active);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2);p.rightMargin=dp(6);chips.addView(x,p);
        x.setOnClickListener(v->select.run());
    }
    private void segment(LinearLayout bar,String text,boolean active,Runnable use){
        TextView t=flat(text,14,active?WHITE:MUTED,active);t.setMinHeight(dp(48));t.setGravity(Gravity.CENTER);
        t.setBackground(pressable(active?shape(CARD,12):null,12));
        t.setSelected(active);t.setOnClickListener(v->use.run());grow(bar,t);
    }
    private String freshness(Data.Cache cache,long now){
        if(refreshing)return "Оновлюю графік…";
        if(cache.state==Data.CacheState.CORRUPT)return "Потрібне оновлення";
        if(cache.state==Data.CacheState.MISSING)return "Графік ще не завантажено";
        if(cache.updated==0||cache.updated>now)return "Час оновлення невідомий";
        return (cache.fresh(now)?"Оновлено ":"Дані можуть застаріти · ")+DateTimeFormatter.ofPattern("dd.MM HH:mm").withZone(Data.KYIV).format(Instant.ofEpochMilli(cache.updated));
    }
    private void dashboard(){
        final boolean reveal=revealSelection;revealSelection=false;
        final boolean dayReveal=revealDay;revealDay=false;
        final int newRowsFrom=revealRowsFrom;revealRowsFrom=-1;
        if(settingAddress)return;
        base();
        final android.content.SharedPreferences preferences=Data.p(this);
        final String q=preferences.getString("queue",""), address=preferences.getString("address","");
        final String current=Profiles.selected(this);
        final LocalDate today=LocalDate.now(Data.KYIV),date=tomorrow?today.plusDays(1):today;
        final Instant now=Instant.now();
        final Data.Cache cache=Data.cache(preferences);
        final boolean corrupt=cache.state==Data.CacheState.CORRUPT;
        final List<Data.Day> all=cache.days;
        final List<Data.Interval> intervals=Data.intervals(all);
        final Data.Day day=Data.day(all,date);
        LinearLayout head=row();
        LinearLayout name=new LinearLayout(this);name.setOrientation(1);
        TextView title=flat("Світло",27,WHITE,true);heading(title);add(name,title,0);
        TextView display=flat(address,12,MUTED,false);display.setContentDescription(address);display.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Адреса").setMessage(address).setPositiveButton("Гаразд",null).show());add(name,display,4);grow(head,name);
        sep(head,6);
        TextView refresh=action("↻","Оновити графік",()->{if(!refreshing)sync();});refresh.setEnabled(!refreshing);head.addView(refresh);
        sep(head,6);
        TextView menu=action("⋯","Налаштування та джерела",()->{});menu.setOnClickListener(v->options(v));head.addView(menu);
        add(root,head,0);
        HorizontalScrollView scroll=new HorizontalScrollView(this);scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout chips=row();scroll.addView(chips);
        View selectedChip=null;
        for(String id:Profiles.all(this)){
            chip(chips,Profiles.title(this,id),id.equals(current),()->{
                revealSelection=!id.equals(Profiles.selected(this));
                Profiles.select(this,id);tomorrow=false;expandIntervals=false;TimelineWidget.updateAll(this);
                if(!Data.fresh(this)&&!refreshing)sync();else dashboard();
            });
            if(id.equals(current))selectedChip=chips.getChildAt(chips.getChildCount()-1);
        }
        chip(chips,"＋ Адреса",false,this::address);
        add(root,scroll,7);
        final View currentChip=selectedChip;if(currentChip!=null)scroll.post(()->scroll.scrollTo(Math.max(0,currentChip.getLeft()-dp(8)),0));

        Data.Interval next=null;
        for(Data.Interval i:intervals)if(i.end.isAfter(now)){next=i;break;}
        LinearLayout hero=card(); LinearLayout heroLine=row();
        String kind=next!=null&&next.state==Data.POSSIBLE?"можливе":"планове";
        String headText=corrupt?"Кеш пошкоджено":next==null?(Data.hasData(Data.day(all,today))?"Далі вимкнень не вказано":"Графіка на сьогодні немає"):
            (next.start.atZone(Data.KYIV).toLocalDate().isAfter(today)?"Завтра · "+kind:
             (next.start.isAfter(now)?"Найближче · "+kind:"Зараз · "+kind));
        grow(heroLine,flat(headText,13,MUTED,true));sep(heroLine,6);
        heroLine.addView(flat("Черга "+q,13,MINT,true));add(hero,heroLine,0);
        if(next!=null){
            LinearLayout metric=row();
            TextView hours=flat(next.hours(),getResources().getConfiguration().screenWidthDp<350?21:24,WHITE,true);
            hours.setFontFeatureSettings("tnum"); // Tabular digits: the minute redraw never shifts the time.
            grow(metric,hours);sep(metric,5);
            metric.addView(flat(next.duration(),15,MINT,true));add(hero,metric,6);
        }
        if(!all.isEmpty()&&!cache.fresh(now.toEpochMilli()))add(hero,flat("Збережений графік",11,MUTED,false),5);
        add(root,hero,8);

        LinearLayout switcher=row();switcher.setPadding(dp(3),dp(3),dp(3),dp(3));
        switcher.setBackground(shape(light?0xffe5ebf2:0xff253745,15));
        segment(switcher,"Сьогодні",!tomorrow,()->{revealDay=tomorrow;tomorrow=false;expandIntervals=false;dashboard();});
        segment(switcher,"Завтра",tomorrow,()->{revealDay=!tomorrow;tomorrow=true;expandIntervals=false;dashboard();});
        add(root,switcher,8);

        LinearLayout graph=card(),graphHeading=row();
        TextView graphTitle=flat("Графік дня",16,WHITE,true);heading(graphTitle);grow(graphHeading,graphTitle);
        graphHeading.addView(flat(date.format(DateTimeFormatter.ofPattern("dd.MM")),12,MUTED,false));
        add(graph,graphHeading,0);
        ImageView img=new ImageView(this);img.setScaleType(ImageView.ScaleType.FIT_XY);
        img.setBackground(shape(0xff1c292f,12));img.setPadding(dp(6),dp(2),dp(6),dp(1));img.setImageBitmap(Chart.bitmap(day,!tomorrow));
        img.setContentDescription("Таймлайн: зелений — немає планового вимкнення; бурштиновий — можливе; червоний — планове; сірий — немає даних.");
        LinearLayout.LayoutParams graphSize=new LinearLayout.LayoutParams(-1,dp(47));graphSize.topMargin=dp(6);graph.addView(img,graphSize);
        LinearLayout legend=row();
        addLegend(legend,"Без вимкн.","За графіком немає вимкнення",light?0xff177956:Chart.COLORS[Data.ON]);
        addLegend(legend,"Можливе","Можливе відключення",light?0xff925315:Chart.COLORS[Data.POSSIBLE]);
        addLegend(legend,"Планове","Планове вимкнення",light?0xffa62532:Chart.COLORS[Data.OFF]);
        addLegend(legend,"Невідомо","Немає опублікованих даних",MUTED);
        add(graph,legend,7);
        final List<View> fresh=new ArrayList<>();
        if(!Data.hasData(day)){
            if(corrupt)small(graph,"Не вдалося прочитати збережений графік. Натисни «Оновити».",9);
            else add(graph,flat("На цю дату графік не опубліковано",13,MUTED,false),9);
        }else{
            List<Data.Interval> visible=new ArrayList<>();
            final Instant left=date.atStartOfDay(Data.KYIV).toInstant(),right=date.plusDays(1).atStartOfDay(Data.KYIV).toInstant();
            for(Data.Interval i:intervals)if(i.end.isAfter(left)&&i.start.isBefore(right))visible.add(i);
            int limit=expandIntervals?visible.size():Math.min(3,visible.size());
            for(int j=0;j<limit;j++){
                Data.Interval i=visible.get(j);
                LinearLayout line=row();int tint=i.state==Data.OFF?(light?0xffa62532:Chart.COLORS[Data.OFF]):(light?0xff925315:Chart.COLORS[Data.POSSIBLE]);
                TextView window=flat("●  "+i.hours(),14,tint,true);window.setFontFeatureSettings("tnum");window.setContentDescription((i.state==Data.OFF?"Планове ":"Можливе ")+i.detail());line.addView(window);
                // The kind is written out, not only coloured, so planned and possible read apart without colour.
                // The time keeps its full width; with large fonts this caption is the part that shortens.
                TextView kindText=flat((i.state==Data.OFF?"планове":"можливе")+" · "+i.duration(),13,MUTED,false);
                kindText.setGravity(Gravity.END);kindText.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                sep(line,8);grow(line,kindText);add(graph,line,8);
                if(newRowsFrom>=0&&j>=newRowsFrom)fresh.add(line);
            }
            if(visible.isEmpty())add(graph,flat("Планових або можливих вимкнень не вказано",13,MUTED,false),9);
            if(visible.size()>3){
                TextView more=flat(expandIntervals?"Згорнути":"Ще "+(visible.size()-3)+"  ▾",14,MINT,true);
                more.setMinHeight(dp(48));more.setGravity(Gravity.CENTER_VERTICAL);
                more.setOnClickListener(v->{preservePosition=true;if(!expandIntervals)revealRowsFrom=3;expandIntervals=!expandIntervals;dashboard();});add(graph,more,0);
            }
        }
        add(root,graph,8);
        LinearLayout footer=row();grow(footer,flat(freshness(cache,now.toEpochMilli()),11,MUTED,false));sep(footer,6);
        footer.addView(action("Більше ↗","Більше застосунків на сайті Osvald Studio",()->openLink(STUDIO_URL)));
        add(root,footer,5);
        if(reveal)reveal(display,hero,graph);
        else if(dayReveal)reveal(graph);
        else if(!fresh.isEmpty())reveal(fresh.toArray(new View[0])); // only the rows that "Ще" just revealed
    }
    /** The selected address changed: its schedule arrives with a short fade. Opacity only, so time labels never move. */
    private void reveal(View... views){
        if(!android.animation.ValueAnimator.areAnimatorsEnabled())return;
        for(View v:views){
            v.setAlpha(0.25f);
            v.animate().alpha(1f).setDuration(200).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        }
    }
    private void addLegend(LinearLayout legend,String display,String full,int color){
        TextView t=flat("● "+display,11,color,true);t.setContentDescription(full);grow(legend,t);
    }
    private void options(View anchor){
        final String region=Data.p(this).getString("region","mk");
        PopupMenu menu=new PopupMenu(this,anchor);
        menu.getMenu().add(0,1,0,"Адреса: назва або видалення");
        menu.getMenu().add(0,2,1,"Сповіщення: "+(Data.p(this).getBoolean("alerts",true)?"увімкнені":"вимкнені"));
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)menu.getMenu().add(0,3,2,"Дозволити сповіщення");
        if(Build.VERSION.SDK_INT>=31&&!getSystemService(AlarmManager.class).canScheduleExactAlarms())menu.getMenu().add(0,4,3,"Дозволити точні нагадування");
        if(android.appwidget.AppWidgetManager.getInstance(this).isRequestPinAppWidgetSupported())menu.getMenu().add(0,5,4,"Додати віджет");
        menu.getMenu().add(0,6,5,"Джерело: "+Regional.sourceLabel(region));
        if(Regional.reportUrl(region)!=null)menu.getMenu().add(0,7,6,"Повідомити про неточність");
        menu.getMenu().add(0,8,7,"Як читати графік");
        menu.getMenu().add(0,9,8,"Більше від Osvald Studio ↗");
        menu.setOnMenuItemClickListener(m->{switch(m.getItemId()){
            case 1:manageAddress();break;
            case 2: boolean enable=!Data.p(this).getBoolean("alerts",true);Data.p(this).edit().putBoolean("alerts",enable).apply();if(enable)notificationPermission();Alerts.replan(this);Toast.makeText(this,enable?"Сповіщення для адреси увімкнено":"Сповіщення для адреси вимкнено",Toast.LENGTH_SHORT).show();break;
            case 3:notificationPermission();break;
            case 4:try{startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName())));}catch(Exception ignored){}break;
            case 5:android.appwidget.AppWidgetManager.getInstance(this).requestPinAppWidget(new ComponentName(this,TimelineWidget.class),null,null);break;
            case 6:openLink(Regional.sourceUrl(region));break;
            case 7:openLink(Regional.reportUrl(region));break;
            case 8:new AlertDialog.Builder(this).setTitle("Як читати графік").setMessage("Зелене — у графіку не вказано вимкнення. Бурштинове — можливе, червоне — планове, сіре — немає даних. Сповіщення надходять за 15 хв і в запланований момент початку та відновлення. Графік не підтверджує фактичний стан світла.").setPositiveButton("Гаразд",null).show();break;
            case 9:openLink(STUDIO_URL);break;
            default:return false;
        }return true;});menu.show();
    }
    void notificationPermission(){if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},11);}
    static String normalized(String s){return Normalizer.normalize(s,Normalizer.Form.NFKC).toLowerCase(new Locale("uk","UA")).replaceAll("[’'ʼ]","").replaceAll("[^\\p{L}\\p{N}]+"," ").trim();}
    interface Reader<T>{T read() throws Exception;}
    interface Result<T>{void okay(T x);}
    <T> void lookup(int ver,TextView status,Reader<T> read,Result<T> result){
        status.setText("Завантажую дані обленерго…");
        work.submit(()->{try{T x=read.read();runOnUiThread(()->{if(!isDestroyed()&&settingAddress&&formVersion==ver){status.setText("");result.okay(x);}});}
            catch(Exception e){runOnUiThread(()->{if(!isDestroyed()&&settingAddress&&formVersion==ver)status.setText("Не вдалося завантажити. Спробуй ще раз.");});}});
    }
    void choose(String title,List<Data.Entry> entries,Result<Data.Entry> cb){
        LinearLayout content=new LinearLayout(this);content.setOrientation(1);content.setPadding(dp(20),dp(8),dp(20),dp(4));
        EditText search=new EditText(this);search.setSingleLine(true);search.setHint("Почни вводити…");content.addView(search);
        ListView list=new ListView(this);content.addView(list,new LinearLayout.LayoutParams(-1,dp(285)));
        List<Data.Entry> visible=new ArrayList<>();
        ArrayAdapter<String> v=new ArrayAdapter<>(this,android.R.layout.simple_list_item_1,new ArrayList<>()); list.setAdapter(v);
        Runnable filter=()->{String[] terms=normalized(search.getText().toString()).split(" ");v.clear();visible.clear();for(Data.Entry e:entries){
            String key=normalized(e.label);boolean matches=true;for(String x:terms)if(!key.contains(x)){matches=false;break;}
            if(matches){visible.add(e);v.add(e.label);}if(visible.size()>=150)break;
        }};
        filter.run();search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int b,int c){filter.run();}public void afterTextChanged(Editable e){}});
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(title).setView(content).setNegativeButton("Скасувати",null).create();
        list.setOnItemClickListener((a,b,n,id)->{if(n<visible.size()){Data.Entry e=visible.get(n);dialog.dismiss();cb.okay(e);}});
        dialog.show();
    }
    void openLink(String url){
        if(url==null||!url.startsWith("https://"))return;
        try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(ActivityNotFoundException ignored){}
    }
    void manageAddress(){
        final String id=Profiles.selected(this);
        new AlertDialog.Builder(this).setTitle(Profiles.title(this,id)).setItems(new String[]{"Змінити назву","Видалити адресу"},(d,k)->{
            if(k==0){
                EditText e=new EditText(this);e.setSingleLine();e.setHint("Дім, робота…");e.setText(Profiles.data(this,id).getString("label",""));
                new AlertDialog.Builder(this).setTitle("Назва адреси").setView(e).setPositiveButton("Зберегти",(a,b)->{
                    Profiles.data(this,id).edit().putString("label",limited(e.getText().toString(),40)).apply();dashboard();TimelineWidget.updateAll(this);
                }).setNegativeButton("Скасувати",null).show();
            }else new AlertDialog.Builder(this).setTitle("Видалити цю адресу?").setPositiveButton("Видалити",(a,b)->{
                Profiles.remove(this,id);Alerts.replan(this);TimelineWidget.updateAll(this);if(Profiles.all(this).isEmpty())address();else dashboard();
            }).setNegativeButton("Скасувати",null).show();
        }).setNegativeButton("Назад",null).show();
    }
    static String limited(String v,int n){v=v.trim();return v.length()>n?v.substring(0,n):v;}
    void address(){pickRegion="mk";pickRegionLabel=Regional.regionLabels()[0];regionForm();}
    void regionForm(){
        settingAddress=true;int ver=++formVersion;base();
        TextView formTitle=label("Нова адреса",37,WHITE,true);heading(formTitle);add(root,formTitle,12);
        small(root,"Зберігай графіки для дому, роботи й близьких.",5);
        String[] labels=Regional.regionLabels(),keys=Regional.regionKeys();
        button(root,pickRegionLabel+"  ▾",12,()->new AlertDialog.Builder(this).setTitle("Область або оператор").setItems(labels,(d,n)->{pickRegion=keys[n];pickRegionLabel=labels[n];regionForm();}).show());
        alias=new EditText(this);alias.setTextColor(WHITE);alias.setHintTextColor(MUTED);alias.setHint("Назва адреси (необов’язково)");alias.setSingleLine();add(root,alias,8);
        LinearLayout panel=panel();add(root,panel,14);TextView status=label("",14,MUTED,false);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE); // TalkBack hears "loading" and lookup errors.
        add(panel,status,0);
        if("mk".equals(pickRegion))mkForm(panel,status,ver);
        else {
            String region=pickRegion;
            if(Regional.addressSupported(region)){
                small(panel,"Знайдемо чергу за адресою через відкриті дані оператора.",2);
                button(panel,"Знайти чергу за адресою",5,()->{
                    if(Regional.needsCity(region))regionalSearch(ver,status,"Населений пункт","Назва населеного пункту",q->Regional.cities(region,q),city->searchStreet(ver,status,region,city));
                    else searchStreet(ver,status,region,new Regional.AddressChoice("",pickRegionLabel));
                });
            }else small(panel,"Для цієї області автоматичний пошук за адресою ще не підключено. Чергу можна обрати вручну.",2);
            EditText fallback=new EditText(this);fallback.setTextColor(WHITE);fallback.setHintTextColor(MUTED);fallback.setHint("Адреса або місце (необов’язково)");fallback.setSingleLine();add(panel,fallback,8);
            button(panel,"Довідник оператора ↗",5,()->openLink(Regional.operatorUrl(region)));
            button(panel,"Обрати відому чергу",6,()->lookup(ver,status,()->Regional.queues(region),qs->{
                if(qs.isEmpty()){status.setText("Джерело зараз не повертає підтверджених черг.");return;}
                selectQueue(qs,q->{String a=limited(fallback.getText().toString(),120);saveAddress(region,a.isEmpty()?pickRegionLabel:a,q);});
            }));
        }
        if(!Profiles.all(this).isEmpty())button(root,"До мого графіка",10,()->{settingAddress=false;++formVersion;dashboard();});
        small(root,"Без ПІБ, номеру телефону та особового рахунку.",14);
    }
    interface RegionalQuery {List<Regional.AddressChoice> get(String q)throws Exception;}
    void regionalSearch(int ver,TextView status,String title,String hint,RegionalQuery query,Result<Regional.AddressChoice> result){
        EditText e=new EditText(this);e.setSingleLine();e.setHint(hint);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(title).setView(e).setPositiveButton("Знайти",null).setNegativeButton("Скасувати",null).create();
        dialog.show();
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v->{
            String text=limited(e.getText().toString(),90);if(text.isEmpty()){e.setError("Введи значення");return;}
            dialog.dismiss();
            lookup(ver,status,()->query.get(text),hits->{
                if(hits.isEmpty()){status.setText("Збігів не знайдено. Перевір написання і спробуй знову.");return;}
                String[] list=new String[hits.size()];for(int j=0;j<hits.size();j++)list[j]=hits.get(j).label;
                new AlertDialog.Builder(this).setTitle(title).setItems(list,(d,n)->result.okay(hits.get(n))).setNegativeButton("Скасувати",null).show();
            });
        });
    }
    void searchStreet(int ver,TextView status,String region,Regional.AddressChoice city){
        regionalSearch(ver,status,"Вулиця","Початок назви вулиці",q->Regional.streets(region,city.id,q),street->
            regionalSearch(ver,status,"Будинок","Номер будинку",q->Regional.houses(region,city.id,street.id,q),home->
                lookup(ver,status,()->Regional.addressQueues(region,city.id,street.id,home.id),qs->{
                    if(qs.isEmpty())status.setText("Оператор не повернув чергу для цього будинку.");
                    else selectQueue(qs,q->saveAddress(region,city.label+", "+street.label+", "+home.label,q));
                })));
    }
    void selectQueue(List<String> list,Result<String> pick){
        if(list.size()==1){pick.okay(list.get(0));return;}
        new AlertDialog.Builder(this).setTitle("Обери чергу").setItems(list.toArray(new String[0]),(a,n)->pick.okay(list.get(n))).setNegativeButton("Скасувати",null).show();
    }
    void mkForm(LinearLayout panel,TextView status,int ver){
        final Data.Entry[] selected={new Data.Entry(171,"м. Миколаїв"),null,null};
        final List<List<Data.Entry>> memo=new ArrayList<>();memo.add(null);memo.add(null);
        final Button[] controls=new Button[3];
        controls[0]=button(panel,"Миколаїв  ▾",4,()->lookup(ver,status,()->Data.entries("filii","idfilial","fullname"),areas->
            choose("Дільниця",areas,area->lookup(ver,status,()->Data.entries("filii/"+area.id+"/ns","idnaspunkt","naznaspunkt"),ns->
                choose("Населений пункт",ns,city->{selected[0]=city;selected[1]=selected[2]=null;memo.set(0,null);memo.set(1,null);controls[0].setText(city.label+"  ▾");controls[1].setText("Обрати вулицю");controls[2].setText("Обрати будинок");controls[2].setEnabled(false);})))));
        controls[1]=button(panel,"Обрати вулицю",6,()->{
            Data.Entry city=selected[0];
            Result<List<Data.Entry>> open=list->choose("Вулиця",list, street->{
                if(city!=selected[0])return;
                selected[1]=street;selected[2]=null;memo.set(1,null);controls[1].setText(street.label);controls[2].setText("Обрати будинок");controls[2].setEnabled(true);status.setText("");
            });
            if(memo.get(0)!=null){open.okay(memo.get(0));return;}
            lookup(ver,status,()->Data.entries("ns/"+city.id+"/street","idstreet","nazstreet"),list->{if(city==selected[0]){memo.set(0,list);open.okay(list);}});
        });
        controls[2]=button(panel,"Обрати будинок",4,()->{
            Data.Entry city=selected[0],street=selected[1];if(street==null)return;
            Result<List<Data.Entry>> open=list->choose("Будинок",list, home->{
                if(street!=selected[1])return;selected[2]=home;controls[2].setText(home.label);
                lookup(ver,status,()->Data.queues(home.id),qs->{
                    if(selected[1]!=street||selected[2]!=home)return;
                    if(qs.isEmpty())status.setText("Для цієї адреси обленерго не повернуло чергу ГПВ.");
                    else selectQueue(qs,q->saveAddress("mk",city.label.replaceFirst("^м[.] +","")+", "+street.label+", "+home.label,q));
                });
            });
            if(memo.get(1)!=null){open.okay(memo.get(1));return;}
            lookup(ver,status,()->Data.entries("street/"+street.id+"/dom","iddom","nazdom"),list->{if(selected[1]==street){memo.set(1,list);open.okay(list);}});
        });controls[2].setEnabled(false);
    }
    void saveAddress(String region,String address,String q){
        String n=alias==null?"":limited(alias.getText().toString(),40);
        if(Profiles.add(this,region,address,q,n)==null){Toast.makeText(this,"Можна зберегти до "+Profiles.LIMIT+" адрес.",Toast.LENGTH_LONG).show();return;}
        settingAddress=false;++formVersion;tomorrow=false;expandIntervals=false;Alerts.replan(this);TimelineWidget.updateAll(this);dashboard();
        notificationPermission();sync();
    }
    @Override public void onBackPressed(){if(settingAddress&&!Data.p(this).getString("queue","").isEmpty()){settingAddress=false;++formVersion;dashboard();}else super.onBackPressed();}
}
