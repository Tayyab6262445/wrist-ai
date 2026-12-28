package com.alphabyte.wristai;
import android.app.*;import android.content.*;import android.content.res.ColorStateList;import android.graphics.*;import android.graphics.drawable.*;import android.net.Uri;import android.os.*;import android.provider.Settings;import android.speech.tts.*;import android.text.*;import android.view.*;import android.widget.*;import java.util.*;import org.json.*;
/** The phone app: Home, Azan, Places, Voice, Settings. Every change saves itself. */
public class HomeActivity extends Activity {
  /** Light theme chosen by the owner: background FFF7F8, soft pink FCE8ED, primary pink D6457E, buttons A8245B, text 47343B, cards white.
   *  PINK is the button colour, also used for accent text because it reads well on white. ROSE is the lighter primary pink for fills. */
  // Owner's palette since 7.9: warm white page, red accent, dark red hero, yellow highlight. PINK is the red accent (name kept).
  static final int PINK=0xFFE63946,ROSE=0xFFF0475A,BLUSH=0xFFFDE8EA,VIOLET=0xFF3D4A8C,INK=0xFF1C1C1E,SOFT=0xFF6E6A6B,BG=0xFFF6F4F1,NAV=0xFFFFFFFF,CARD=0xFFFFFFFF,LINE=0xFFECE7E3,ROW=0xFFFAF8F6,SEL=0xFFFDE8EA,OK=0xFF1DB37A,WARN=0xFFFFB020,TAP=0x26E63946,YELLOW=0xFFFFC629,DARK=0xFF1E1416,CRIMSON=0xFFB0202F;
  /** Page numbers in the order of the bottom bar. */
  private static final int[] ORDER={0,5,6,2,4};
  private int tab;private LinearLayout page,nav;private ScrollView scroll;private TextToSpeech tts;private boolean ttsReady;private boolean built;
  /** A newer version was found: show its card at the top of Home. */
  private final Runnable fresh=new Runnable(){public void run(){if(built&&tab==0)show(0);}};
  private interface Do{void go();}private interface Set{void to(boolean v);}private interface Pick{void at(int i);}private interface Txt{void is(String s);}
  private SharedPreferences p(){return Store.p(this);}
  private int d(float v){return Math.round(v*getResources().getDisplayMetrics().density);}

  @Override protected void onCreate(Bundle b){
    super.onCreate(b);LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setFitsSystemWindows(true);root.setBackgroundColor(BG);
    scroll=new ScrollView(this);scroll.setClipToPadding(false);page=new LinearLayout(this);page.setOrientation(LinearLayout.VERTICAL);page.setPadding(d(16),d(12),d(16),d(28));scroll.addView(page);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
    View top=new View(this);top.setBackgroundColor(LINE);root.addView(top,-1,d(1));
    nav=new LinearLayout(this);nav.setBackgroundColor(NAV);nav.setPadding(d(6),d(8),d(6),d(8));root.addView(nav,-1,-2);setContentView(root);
    // Dark status and navigation bar icons on the light background.
    try{getWindow().getDecorView().setSystemUiVisibility(0x2000|(Build.VERSION.SDK_INT>=26?0x10:0));}catch(Throwable e){}
    String[] n={"Home","Plan","Health","Places","Settings"};int[] ic={R.drawable.nav_home,R.drawable.nav_plan,R.drawable.nav_body,R.drawable.nav_places,R.drawable.nav_settings};
    for(int i=0;i<5;i++){final int k=ORDER[i];LinearLayout c=new LinearLayout(this);c.setOrientation(LinearLayout.VERTICAL);c.setGravity(Gravity.CENTER);c.setPadding(0,d(6),0,d(6));c.setMinimumHeight(d(52));
      ImageView v=new ImageView(this);v.setImageResource(ic[i]);c.addView(v,d(22),d(22));TextView t=new TextView(this);t.setText(n[i]);t.setTextSize(12);t.setGravity(Gravity.CENTER);c.addView(t);c.setContentDescription(n[i]);
      c.setOnClickListener(new View.OnClickListener(){public void onClick(View x){show(k);}});nav.addView(c,new LinearLayout.LayoutParams(0,-2,1));}
    tab=b!=null?b.getInt("tab"):"android.intent.action.VIEW_PERMISSION_USAGE".equals(getIntent().getAction())?6:getIntent().getIntExtra("tab",0);
    tts=new TextToSpeech(this,new TextToSpeech.OnInitListener(){public void onInit(int s){ttsReady=s==TextToSpeech.SUCCESS;if(ttsReady&&tab==3&&built)show(3);}});
    if(b==null)Updater.check(this,false,fresh);
  }
  @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putInt("tab",tab);}
  @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);tab=i.getIntExtra("tab",tab);}
  @Override protected void onResume(){super.onResume();Guard.alive(this);Updater.resumed(this);Store.refreshLocation(this);Prayer.schedule(this);Day.plan(this);Hub.start(this);built=true;int y=scroll.getScrollY();show(tab);final int k=y;scroll.post(new Runnable(){public void run(){scroll.scrollTo(0,k);}});}
  @Override protected void onDestroy(){if(tts!=null)tts.shutdown();super.onDestroy();}
  @Override public void onRequestPermissionsResult(int r,String[] q,int[] g){Hub.start(this);if(r==3||r==4){Guard.snap=null;Hub.guard();}if(Hub.me!=null)Hub.me.onStartCommand(null,0,0);boolean no=false;for(int x:g)no|=x!=0;if(no)toast(r==3?"Some health data was not allowed. You can change it in Health Connect.":"Some were not allowed. You can change it in Settings, Apps, Wrist AI, Permissions.");show(tab);}

  // ---- building blocks
  private GradientDrawable box(int col,int r){GradientDrawable g=new GradientDrawable();g.setColor(col);g.setCornerRadius(d(r));return g;}
  /** A gentle pink gradient for main buttons and accents. */
  private GradientDrawable glow(int r){GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{ROSE,PINK});g.setCornerRadius(d(r));return g;}
  /** An icon tinted in a colour, on a rounded square or circle. */
  private ImageView icon(int res,int tint,int bg,int size,int r){ImageView v=new ImageView(this);v.setImageResource(res);v.setColorFilter(tint);int p=size/4;v.setPadding(d(p),d(p),d(p),d(p));if(bg!=0)v.setBackground(box(bg,r));return v;}
  private GradientDrawable edge(int col,int r,int line){GradientDrawable g=box(col,r);g.setStroke(d(1),line);return g;}
  private TextView text(ViewGroup to,String s,float sp,int col,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(sp);t.setTextColor(col);t.setLineSpacing(0,1.15f);if(bold)t.setTypeface(Typeface.create("sans-serif-medium",0));to.addView(t,-1,-2);return t;}
  private LinearLayout card(String title){LinearLayout c=new LinearLayout(this);c.setOrientation(LinearLayout.VERTICAL);c.setBackground(edge(CARD,22,LINE));c.setPadding(d(18),d(16),d(18),d(16));LinearLayout.LayoutParams l=new LinearLayout.LayoutParams(-1,-2);l.bottomMargin=d(14);page.addView(c,l);
    if(title!=null){LinearLayout t=new LinearLayout(this);t.setGravity(Gravity.CENTER_VERTICAL);t.setPadding(0,0,0,d(8));View dot=new View(this);dot.setBackground(glow(4));t.addView(dot,d(4),d(18));TextView n=new TextView(this);n.setText(title);n.setTextSize(18);n.setTextColor(INK);n.setTypeface(Typeface.create("sans-serif-medium",0));n.setPadding(d(10),0,0,0);t.addView(n,new LinearLayout.LayoutParams(0,-2,1));c.addView(t,-1,-2);}return c;}
  private TextView button(ViewGroup to,String s,boolean main,final Do r){
    TextView b=new TextView(this);b.setText(s);b.setTextSize(15);b.setGravity(Gravity.CENTER);b.setTypeface(Typeface.create("sans-serif-medium",0));b.setTextColor(main?0xFFFFFFFF:PINK);b.setMinHeight(d(50));b.setPadding(d(14),d(10),d(14),d(10));
    GradientDrawable g=main?box(PINK,25):edge(0xFFFFFFFF,25,0xFFE6DCD8);b.setBackground(new RippleDrawable(ColorStateList.valueOf(main?0x40FFFFFF:TAP),g,box(-1,25)));b.setClickable(true);b.setFocusable(true);
    b.setOnClickListener(new View.OnClickListener(){public void onClick(View v){r.go();}});LinearLayout.LayoutParams l=new LinearLayout.LayoutParams(-1,-2);l.topMargin=d(8);to.addView(b,l);return b;}
  private void toggle(ViewGroup to,String t,String sub,boolean v,final Set r){
    LinearLayout w=new LinearLayout(this);w.setGravity(Gravity.CENTER_VERTICAL);w.setMinimumHeight(d(52));LinearLayout x=new LinearLayout(this);x.setOrientation(LinearLayout.VERTICAL);text(x,t,15.5f,INK,false);if(sub!=null)text(x,sub,13,SOFT,false);w.addView(x,new LinearLayout.LayoutParams(0,-2,1));
    final Switch s=new Switch(this);s.setChecked(v);s.setContentDescription(t);s.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener(){public void onCheckedChanged(CompoundButton c,boolean on){r.to(on);}});w.addView(s);w.setPadding(0,d(4),0,d(4));w.setOnClickListener(new View.OnClickListener(){public void onClick(View c){s.toggle();}});to.addView(w,-1,-2);}
  private void flag(ViewGroup to,String t,String sub,final String key,boolean def){toggle(to,t,sub,p().getBoolean(key,def),new Set(){public void to(boolean v){p().edit().putBoolean(key,v).apply();}});}
  private void choose(ViewGroup to,String label,final String[] items,final int now,final Pick r){
    text(to,label,13,SOFT,false).setPadding(0,d(8),0,0);Spinner s=new Spinner(this);ArrayAdapter<String> a=new ArrayAdapter<String>(this,android.R.layout.simple_spinner_item,items);a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(a);s.setSelection(Math.max(0,Math.min(now,items.length-1)),false);s.setContentDescription(label);
    final int[] last={now};s.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> q,View v,int i,long d){if(i!=last[0]){last[0]=i;r.at(i);}}public void onNothingSelected(AdapterView<?> q){}});to.addView(s,-1,d(48));}
  private EditText field(ViewGroup to,String label,String v,int type,final Txt r){
    text(to,label,13,SOFT,false).setPadding(0,d(8),0,0);EditText e=new EditText(this);e.setInputType(InputType.TYPE_CLASS_TEXT|type);e.setSingleLine(true);e.setText(v);e.setTextColor(INK);e.setTextSize(15.5f);e.setContentDescription(label);
    e.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int b,int c){}public void onTextChanged(CharSequence s,int a,int b,int c){}public void afterTextChanged(Editable s){r.is(s.toString().trim());}});
    if((type&0xFF0)!=InputType.TYPE_TEXT_VARIATION_PASSWORD){to.addView(e,-1,-2);return e;}
    final EditText fe=e;final boolean[] shown={false};LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.addView(e,new LinearLayout.LayoutParams(0,-2,1));
    final ImageView eye=icon(R.drawable.ic_eye,PINK,0,24,0);eye.setPadding(d(10),d(10),d(10),d(10));eye.setContentDescription("Show "+label);
    eye.setOnClickListener(new View.OnClickListener(){public void onClick(View v){shown[0]=!shown[0];fe.setInputType(InputType.TYPE_CLASS_TEXT|(shown[0]?InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD:InputType.TYPE_TEXT_VARIATION_PASSWORD));
      try{fe.setSelection(fe.length());}catch(RuntimeException x){}eye.setImageResource(shown[0]?R.drawable.ic_eye_off:R.drawable.ic_eye);eye.setContentDescription((shown[0]?"Hide ":"Show ")+label);}});
    row.addView(eye,d(44),d(44));to.addView(row,-1,-2);return e;}
  private void save(String k,String v){p().edit().putString(k,v).apply();}
  private EditText field(ViewGroup to,String label,final String key,String v,int type){return field(to,label,v,type,new Txt(){public void is(String s){save(key,s);}});}
  private void slide(ViewGroup to,String label,final String key){text(to,label,13,SOFT,false).setPadding(0,d(10),0,d(2));SeekBar s=new SeekBar(this);s.setMax(100);s.setProgress(p().getInt(key,50));s.setContentDescription(label);s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int v,boolean u){if(u)p().edit().putInt(key,v).apply();}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){hear(false);}});to.addView(s,-1,d(40));}
  private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
  private boolean has(String q){return checkSelfPermission("android.permission."+q)==0;}
  private void open(String action,boolean pkg){try{startActivity(pkg?new Intent(action,Uri.parse("package:"+getPackageName())):new Intent(action));}catch(RuntimeException e){try{startActivity(new Intent(Settings.ACTION_SETTINGS));}catch(RuntimeException x){}}}

  private void show(int k){
    if(k!=tab)scroll.scrollTo(0,0);tab=k;View f=getCurrentFocus();if(f!=null)f.clearFocus();page.removeAllViews();
    int top=sub(k)?4:k;for(int i=0;i<5;i++){LinearLayout c=(LinearLayout)nav.getChildAt(i);boolean me=ORDER[i]==top;int col=me?0xFFFFFFFF:SOFT;((ImageView)c.getChildAt(0)).setColorFilter(col);((TextView)c.getChildAt(1)).setTextColor(col);c.setBackground(me?box(PINK,16):null);}
    if(k==0)home();else if(k==2){head("Places");places();}else if(k==5){head("Plan");plan();}else if(k==6){head("Health");bodyTab();}else if(!sub(k)){tab=4;head("Settings");settings();}
    else{bar(k);if(k==1)azan();else if(k==3)voice();else if(k==11)aiPage();else if(k==12)listenPage();else if(k==13)alertsPage();else if(k==15)projectsPage();else if(k==16)pcPage();else if(k==17)sosPage();else appPage();}
  }
  /** Pages that open from Settings and have a back arrow. */
  private static boolean sub(int k){return k==1||k==3||k>=11&&k<=18&&k!=14;}
  private static String title(int k){return k==1?"Prayer times":k==3?"Voice":k==11?"AI":k==12?"Listening":k==13?"Spoken alerts":k==15?"Projects":k==16?"Your PC":k==17?"Emergency":"About and help";}
  @Override public void onBackPressed(){if(sub(tab))show(4);else if(tab!=0)show(0);else super.onBackPressed();}
  /** The big title at the top of a main tab. */
  private void head(String t){TextView h=text(page,t,28,INK,true);h.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));h.setPadding(d(4),d(8),0,d(14));}
  /** Back arrow and title for a page inside Settings. */
  private void bar(int k){LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER_VERTICAL);r.setPadding(0,d(2),0,d(12));
    ImageView b=icon(R.drawable.ic_back,INK,CARD,40,20);b.setContentDescription("Back");b.setBackground(new RippleDrawable(ColorStateList.valueOf(TAP),edge(CARD,20,LINE),null));b.setOnClickListener(new View.OnClickListener(){public void onClick(View v){show(4);}});r.addView(b,d(40),d(40));
    TextView t=new TextView(this);t.setText(title(k));t.setTextSize(22);t.setTextColor(INK);t.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));t.setPadding(d(14),0,0,0);r.addView(t);page.addView(r,-1,-2);}
  /** A group of Settings rows: a small label, then one white card. */
  private LinearLayout group(String name){TextView g=text(page,name.toUpperCase(Locale.ENGLISH),12,SOFT,true);g.setLetterSpacing(0.08f);g.setPadding(d(6),d(6),0,d(8));
    LinearLayout c=new LinearLayout(this);c.setOrientation(LinearLayout.VERTICAL);c.setBackground(edge(CARD,20,LINE));c.setPadding(d(4),d(4),d(4),d(4));LinearLayout.LayoutParams l=new LinearLayout.LayoutParams(-1,-2);l.bottomMargin=d(18);page.addView(c,l);return c;}
  /** One Settings row: icon, title, a short status, and an arrow. */
  private void row(LinearLayout c,int res,String t,String sub,final int to){if(c.getChildCount()>0){View ln=new View(this);ln.setBackgroundColor(LINE);LinearLayout.LayoutParams ll=new LinearLayout.LayoutParams(-1,d(1));ll.leftMargin=d(62);c.addView(ln,ll);}
    LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER_VERTICAL);r.setPadding(d(12),d(12),d(12),d(12));r.setContentDescription(t);r.setBackground(new RippleDrawable(ColorStateList.valueOf(TAP),null,box(-1,16)));
    int[] tc=tint(res);r.addView(icon(res,tc[0],tc[1],38,12),d(38),d(38));LinearLayout x=new LinearLayout(this);x.setOrientation(LinearLayout.VERTICAL);x.setPadding(d(14),0,d(8),0);
    text(x,t,16,INK,true);TextView st=text(x,sub,13,SOFT,false);st.setSingleLine(true);st.setEllipsize(TextUtils.TruncateAt.END);r.addView(x,new LinearLayout.LayoutParams(0,-2,1));
    ImageView go=icon(R.drawable.ic_chevron,0xFFB9B2B0,0,24,0);go.setPadding(0,0,0,0);r.addView(go,d(20),d(20));
    r.setOnClickListener(new View.OnClickListener(){public void onClick(View v){show(to);}});c.addView(r,-1,-2);}

  // ---- Home
  private boolean mic(){return has("RECORD_AUDIO")&&(Build.VERSION.SDK_INT<31||has("BLUETOOTH_CONNECT"));}
  private boolean assistant(){String a=Settings.Secure.getString(getContentResolver(),"assistant");return a!=null&&a.startsWith(getPackageName());}
  private boolean ears(){String a=Settings.Secure.getString(getContentResolver(),"enabled_notification_listeners");return a!=null&&a.contains(getPackageName()+"/");}
  private boolean always(){return Build.VERSION.SDK_INT<29?has("ACCESS_FINE_LOCATION"):has("ACCESS_BACKGROUND_LOCATION");}
  private boolean battery(){return ((PowerManager)getSystemService(POWER_SERVICE)).isIgnoringBatteryOptimizations(getPackageName());}
  private void step(ViewGroup c,String t,String why,String b,Do r){text(c,t,15.5f,INK,true).setPadding(0,d(8),0,0);text(c,why,13,SOFT,false);button(c,b,false,r);}
  private void home(){
    // Header: greeting, date, watch badge and a status chip.
    LinearLayout o=new LinearLayout(this);o.setOrientation(LinearLayout.VERTICAL);o.setPadding(d(20),d(20),d(20),d(18));
    GradientDrawable hg=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{DARK,CRIMSON,0xFFC8283A});hg.setCornerRadius(d(26));o.setBackground(hg);
    LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);LinearLayout left=new LinearLayout(this);left.setOrientation(LinearLayout.VERTICAL);
    int hr=Calendar.getInstance().get(Calendar.HOUR_OF_DAY);TextView dt=new TextView(this);dt.setText(new java.text.SimpleDateFormat("EEEE d MMMM",Locale.ENGLISH).format(new Date()).toUpperCase(Locale.ENGLISH));dt.setTextSize(11.5f);dt.setTextColor(0xFFFFFFFF);dt.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));dt.setPadding(d(10),d(4),d(10),d(4));dt.setBackground(box(0x33FFFFFF,12));left.addView(dt,new LinearLayout.LayoutParams(-2,-2));
    LinearLayout gr=new LinearLayout(this);gr.setPadding(0,d(10),0,0);TextView g1=new TextView(this);g1.setText((hr<5?"Good night":hr<12?"Good morning":hr<17?"Good afternoon":"Good evening")+", ");g1.setTextSize(25);g1.setTextColor(0xFFFFFFFF);g1.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));gr.addView(g1);
    TextView g2=new TextView(this);g2.setText("TJ");g2.setTextSize(25);g2.setTextColor(YELLOW);g2.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));gr.addView(g2);left.addView(gr);
    text(left,"Wrist AI \u00B7 your watch assistant",13.5f,0xCCFFFFFF,false);
    row.addView(left,new LinearLayout.LayoutParams(0,-2,1));row.addView(icon(R.drawable.ic_watch,DARK,YELLOW,56,28),d(56),d(56));o.addView(row,-1,-2);
    boolean need=!mic()||!Store.ready(this)||!assistant();LinearLayout pill=new LinearLayout(this);pill.setGravity(Gravity.CENTER_VERTICAL);pill.setPadding(d(12),d(8),d(14),d(8));pill.setBackground(box(0x26FFFFFF,20));
    View dot=new View(this);dot.setBackground(box(need?WARN:OK,5));pill.addView(dot,d(10),d(10));TextView pt=new TextView(this);pt.setText(need?"A few steps left to finish setup":"Ready. Tap the voice icon on your watch.");pt.setTextSize(13.5f);pt.setTextColor(0xFFFFFFFF);pt.setPadding(d(8),0,0,0);pill.addView(pt);
    LinearLayout.LayoutParams pl=new LinearLayout.LayoutParams(-2,-2);pl.topMargin=d(14);o.addView(pill,pl);
    LinearLayout.LayoutParams l=new LinearLayout.LayoutParams(-1,-2);l.bottomMargin=d(14);page.addView(o,l);
    // Quick actions.
    LinearLayout qa=new LinearLayout(this);qa.setPadding(0,0,0,d(6));
    quick(qa,R.drawable.ic_mic,"Talk",new Do(){public void go(){startActivity(new Intent(HomeActivity.this,VoiceActivity.class).setAction("test"));}});
    quick(qa,R.drawable.ic_headset,"Briefing",new Do(){public void go(){toast("Getting it ready");Day.briefNow(HomeActivity.this);}});
    quick(qa,R.drawable.ic_watch,"Find watch",new Do(){public void go(){boolean on=Hub.finding();Hub.start(HomeActivity.this);Hub.find(HomeActivity.this);toast(on?"Stopped":"Ringing your watch for 30 seconds. Tap again to stop.");}});
    quick(qa,R.drawable.ic_add,"Add task",new Do(){public void go(){task(Day.tasks(HomeActivity.this),null);}});
    quick(qa,R.drawable.ic_pin,"Save place",new Do(){public void go(){edit(null);}});
    page.addView(qa,-1,-2);
    boolean more=!ears()||!always()||!battery()||!(has("READ_CONTACTS")&&has("CALL_PHONE")&&has("READ_CALENDAR")&&has("SEND_SMS"))||Build.VERSION.SDK_INT>=33&&!has("POST_NOTIFICATIONS");
    if(need||more){LinearLayout c=card("Finish setup");
      final List<String> q=new ArrayList<String>();for(String s:new String[]{"RECORD_AUDIO","READ_CONTACTS","CALL_PHONE","ACCESS_FINE_LOCATION","ACCESS_COARSE_LOCATION","READ_CALENDAR","SEND_SMS"})if(!has(s))q.add("android.permission."+s);if(Build.VERSION.SDK_INT>=31&&!has("BLUETOOTH_CONNECT"))q.add("android.permission.BLUETOOTH_CONNECT");if(Build.VERSION.SDK_INT>=33&&!has("POST_NOTIFICATIONS"))q.add("android.permission.POST_NOTIFICATIONS");
      if(!q.isEmpty())step(c,"Permissions","Mic, Bluetooth, contacts, calls, location, calendar, SMS and notifications","Allow permissions",new Do(){public void go(){requestPermissions(q.toArray(new String[0]),1);}});
      if(!Store.ready(this))step(c,"AI key","Needed to answer questions","Add your key",new Do(){public void go(){show(11);}});
      if(!assistant())step(c,"Default assistant","So the watch icon opens Wrist AI","Choose Wrist AI",new Do(){public void go(){open("android.settings.VOICE_INPUT_SETTINGS",false);}});
      if(!ears())step(c,"Hear calls and messages","Turn on Wrist AI in the list. If Android says it is restricted: open App info below, tap the three dots at the top, then Allow restricted settings, and try again.","Open notification access",new Do(){public void go(){open("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS",false);}});
      if(!ears())button(c,"Open App info",false,new Do(){public void go(){open("android.settings.APPLICATION_DETAILS_SETTINGS",true);}});
      if(has("ACCESS_FINE_LOCATION")&&!always())step(c,"Location all the time","So I notice when you arrive somewhere. Choose Allow all the time.","Allow all the time",new Do(){public void go(){requestPermissions(new String[]{"android.permission.ACCESS_BACKGROUND_LOCATION"},2);}});
      if(!battery())step(c,"Keep running","Stops Android from putting the app to sleep","Allow in background",new Do(){public void go(){open("android.settings.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS",true);}});
    }
    LinearLayout c;if(Updater.waiting(this)){c=card("Update ready");String nt=p().getString("newNotes","");text(c,nt.isEmpty()?"A newer Wrist AI is out. Your key and settings stay.":nt,14,SOFT,false);button(c,"Update now",true,new Do(){public void go(){Updater.now(HomeActivity.this);}});}
    if(Guard.on(this)&&(!Guard.canSense(this)||Build.VERSION.SDK_INT>=34&&!Guard.canRead(this))){c=card("New: Guardian");text(c,"Walk coach, heart rate alerts, sitting reminders and a morning body report.",14,SOFT,false);button(c,"Set it up",true,new Do(){public void go(){show(6);}});}
    dashboard();
  }
  /** A round quick-action button with a label under it. */
  private void quick(LinearLayout to,int res,String label,final Do r){
    LinearLayout w=new LinearLayout(this);w.setOrientation(LinearLayout.VERTICAL);w.setGravity(Gravity.CENTER_HORIZONTAL);w.setPadding(d(4),d(10),d(4),d(10));w.setContentDescription(label);
    w.setBackground(new RippleDrawable(ColorStateList.valueOf(TAP),edge(CARD,20,LINE),null));w.addView(icon(res,0xFFFFFFFF,PINK,44,22),d(44),d(44));
    TextView t=new TextView(this);t.setText(label);t.setTextSize(12.5f);t.setTextColor(INK);t.setGravity(Gravity.CENTER);t.setPadding(0,d(6),0,0);w.addView(t,-1,-2);
    w.setOnClickListener(new View.OnClickListener(){public void onClick(View v){r.go();}});LinearLayout.LayoutParams l=new LinearLayout.LayoutParams(0,-2,1);l.leftMargin=d(4);l.rightMargin=d(4);to.addView(w,l);
  }
  /** A dashboard tile: icon, label, big value and a short line under it. Tapping opens the tab with the details. */
  private int[] tint(int res){if(res==R.drawable.ic_moon||res==R.drawable.ic_air)return new int[]{VIOLET,0xFFE8EAF4};if(res==R.drawable.row_moon)return new int[]{VIOLET,0xFFE8EAF4};if(res==R.drawable.ic_cloud||res==R.drawable.ic_pc||res==R.drawable.row_cloud)return new int[]{0xFF2F80ED,0xFFE3EEFD};if(res==R.drawable.ic_info||res==R.drawable.row_mic)return new int[]{0xFF5B5F6B,0xFFEDEEF1};if(res==R.drawable.row_ai)return new int[]{0xFF7C4DDB,0xFFEFE8FC};if(res==R.drawable.ic_shield)return new int[]{OK,0xFFDDF5EA};
    if(res==R.drawable.ic_walk||res==R.drawable.ic_battery)return new int[]{OK,0xFFDDF5EA};if(res==R.drawable.ic_event)return new int[]{0xFFB7791F,0xFFFFF3D6};return new int[]{PINK,BLUSH};}
  private LinearLayout tile(LinearLayout to,int res,String label,String value,String sub,final int tab){
    LinearLayout w=new LinearLayout(this);w.setOrientation(LinearLayout.VERTICAL);w.setPadding(d(14),d(14),d(14),d(14));w.setContentDescription(label+": "+value);
    w.setBackground(new RippleDrawable(ColorStateList.valueOf(TAP),edge(CARD,20,LINE),null));
    LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);int[] tc=tint(res);top.addView(icon(res,tc[0],tc[1],34,12),d(34),d(34));
    TextView n=new TextView(this);n.setText(label);n.setTextSize(12.5f);n.setTextColor(SOFT);n.setPadding(d(8),0,0,0);top.addView(n,new LinearLayout.LayoutParams(0,-2,1));w.addView(top,-1,-2);
    TextView v=text(w,value,20,INK,true);v.setPadding(0,d(10),0,0);v.setSingleLine(true);v.setEllipsize(TextUtils.TruncateAt.END);
    if(sub!=null){TextView s=text(w,sub,12.5f,SOFT,false);s.setMaxLines(2);s.setEllipsize(TextUtils.TruncateAt.END);}
    w.setOnClickListener(new View.OnClickListener(){public void onClick(View x){show(tab);}});
    LinearLayout.LayoutParams l=new LinearLayout.LayoutParams(0,-1,1);l.leftMargin=d(5);l.rightMargin=d(5);to.addView(w,l);return w;
  }
  private LinearLayout pair(){LinearLayout r=new LinearLayout(this);LinearLayout.LayoutParams l=new LinearLayout.LayoutParams(-1,-2);l.bottomMargin=d(10);l.leftMargin=-d(5);l.rightMargin=-d(5);page.addView(r,l);return r;}
  private static String rs(double v){return "Rs "+String.format(Locale.US,"%,d",Math.round(v));}
  /** Today at a glance: prayer, weather, steps, tasks, calendar, battery, air and projects. */
  private void dashboard(){
    TextView h=text(page,"Today",19,INK,true);h.setPadding(d(4),d(10),0,d(10));
    long now=System.currentTimeMillis();LinearLayout r=pair();
    try{long[] n=Prayer.next(this,false);if(n==null)tile(r,R.drawable.ic_moon,"Next prayer","Not set","Allow location on this tab",1);else tile(r,R.drawable.ic_moon,"Next prayer",Prayer.clock(n[1]),Lines.PRAYER[(int)n[0]],1);}catch(RuntimeException e){tile(r,R.drawable.ic_moon,"Next prayer","Not set",null,1);}
    if(p().contains("tempNow")){int rain=Math.round(p().getFloat("rainNow",-1));tile(r,R.drawable.ic_cloud,"Weather",Math.round(p().getFloat("tempNow",0))+"°C",rain>=0?"Rain "+rain+"% in the next 2 hours":Store.city(this),6);}
    else tile(r,R.drawable.ic_cloud,"Weather","Waiting","Comes with your location",6);
    r=pair();
    try{int st=Guard.today(this),g=Math.max(1,Guard.goal(this));LinearLayout t=tile(r,R.drawable.ic_walk,"Steps",String.format(Locale.US,"%,d",st),st>=g?"Goal done!":String.format(Locale.US,"%,d",g-st)+" to go",6);
      ProgressBar b=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);b.setMax(g);b.setProgress(Math.min(st,g));b.setProgressTintList(ColorStateList.valueOf(ROSE));b.setProgressBackgroundTintList(ColorStateList.valueOf(BLUSH));LinearLayout.LayoutParams bl=new LinearLayout.LayoutParams(-1,d(8));bl.topMargin=d(8);t.addView(b,bl);}
    catch(RuntimeException e){tile(r,R.drawable.ic_walk,"Steps","0",null,6);}
    try{String today=Day.today();JSONArray ta=Day.tasks(this);List<JSONObject> op=new ArrayList<JSONObject>(Books.late(ta,today));op.addAll(Books.open(ta,today));int all=0,dn=0;for(int i=0;i<ta.length();i++){JSONObject o=ta.optJSONObject(i);if(o!=null&&o.optString("day").equals(today)){all++;if(o.optBoolean("done"))dn++;}}
      LinearLayout t=tile(r,R.drawable.ic_check,"Tasks",op.isEmpty()?"All done":op.size()+" open",op.isEmpty()?"Nothing left for today":op.get(0).optString("text"),5);
      if(all>0){ProgressBar b=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);b.setMax(all);b.setProgress(dn);b.setProgressTintList(ColorStateList.valueOf(ROSE));b.setProgressBackgroundTintList(ColorStateList.valueOf(BLUSH));LinearLayout.LayoutParams bl=new LinearLayout.LayoutParams(-1,d(8));bl.topMargin=d(8);t.addView(b,bl);}}catch(RuntimeException e){tile(r,R.drawable.ic_check,"Tasks","None",null,5);}
    r=pair();
    if(!has("READ_CALENDAR"))tile(r,R.drawable.ic_event,"Next event","Calendar off","Allow it in setup",5);
    else{List<String> ev=new ArrayList<String>();try{ev=Day.lines(this,now,Books.at(now,1,0));}catch(RuntimeException e){}tile(r,R.drawable.ic_event,"Next event",ev.isEmpty()?"Free":ev.get(0),ev.isEmpty()?"Nothing more today":ev.size()>1?(ev.size()-1)+" more today":"Last one today",5);}
    int bat=-1;try{bat=((BatteryManager)getSystemService(BATTERY_SERVICE)).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);}catch(RuntimeException e){}
    tile(r,R.drawable.ic_battery,"Phone battery",bat<0?"Unknown":bat+"%",bat>=0&&bat<=20?"Charge soon":"Alerts at 20% and 10%",13);
    r=pair();    int aq=p().getInt("aqi",-1);boolean fresh=aq>=0&&Guard.now()-p().getLong("aqiAt",0)<6*3600000L;tile(r,R.drawable.ic_air,"Air quality",fresh?""+aq:"Not yet",fresh?Body.airName(aq):"Checked every few hours",6);
    if(Cloud.on(this)){int bad=p().getInt("cloudBad",0);long ca=p().getLong("cloudAt",0);tile(r,R.drawable.ic_bell,"Projects",ca==0?"Not checked yet":bad==0?"All running":bad==1?"1 problem":bad+" problems",ca==0?"First check within "+Cloud.EVERY_MIN+" minutes":p().getString("cloudState","").split("\n")[0],15);}
    // Where you are, full width.
    LinearLayout w=new LinearLayout(this);w.setGravity(Gravity.CENTER_VERTICAL);w.setPadding(d(14),d(12),d(14),d(12));w.setBackground(new RippleDrawable(ColorStateList.valueOf(TAP),edge(CARD,20,LINE),null));w.setContentDescription("Where you are");
    w.addView(icon(R.drawable.ic_pin,PINK,BLUSH,34,12),d(34),d(34));LinearLayout x=new LinearLayout(this);x.setOrientation(LinearLayout.VERTICAL);x.setPadding(d(10),0,0,0);
    TextView a=new TextView(this);a.setText("You are at");a.setTextSize(12.5f);a.setTextColor(SOFT);x.addView(a);TextView b=new TextView(this);b.setText(here());b.setTextSize(16);b.setTextColor(INK);b.setTypeface(Typeface.create("sans-serif-medium",0));x.addView(b);
    w.addView(x,new LinearLayout.LayoutParams(0,-2,1));TextView go=new TextView(this);go.setText("\u203A");go.setTextSize(24);go.setTextColor(SOFT);w.addView(go);
    w.setOnClickListener(new View.OnClickListener(){public void onClick(View v){show(2);}});LinearLayout.LayoutParams wl=new LinearLayout.LayoutParams(-1,-2);wl.bottomMargin=d(14);page.addView(w,wl);
    List<String[]> hs=Store.history(this);if(!hs.isEmpty()){LinearLayout c=card("Recent chat");for(int i=Math.max(0,hs.size()-4);i<hs.size();i++){boolean me=hs.get(i)[0].equals("user");
      TextView t=new TextView(this);t.setText(hs.get(i)[1]);t.setTextSize(14);t.setTextColor(me?0xFFFFFFFF:INK);t.setPadding(d(12),d(8),d(12),d(8));t.setBackground(box(me?ROSE:ROW,14));t.setMaxLines(4);t.setEllipsize(TextUtils.TruncateAt.END);
      LinearLayout.LayoutParams tl=new LinearLayout.LayoutParams(-2,-2);tl.topMargin=d(6);tl.gravity=me?Gravity.END:Gravity.START;if(me)tl.leftMargin=d(40);else tl.rightMargin=d(40);c.addView(t,tl);}}
  }
  private String here(){try{String in=new JSONObject(p().getString("placeState","{}")).optString("in","");JSONArray a=Store.places(this);for(int i=0;i<a.length();i++)if(a.getJSONObject(i).optString("id").equals(in))return a.getJSONObject(i).optString("name");}catch(JSONException e){}return p().contains("lat")?"a place without a name":"unknown, location is off";}

  // ---- Plan
  private void flagPlan(ViewGroup c,String t,String sub,final String key){toggle(c,t,sub,p().getBoolean(key,true),new Set(){public void to(boolean v){p().edit().putBoolean(key,v).apply();Day.plan(HomeActivity.this);}});}
  private void plan(){
    LinearLayout c=card("Tasks");final JSONArray a=Day.tasks(this);final String today=Day.today(),tom=Books.ymd(Books.at(System.currentTimeMillis(),1,12));
    int all=0,dn=0;for(int i=0;i<a.length();i++){JSONObject t=a.optJSONObject(i);if(t!=null&&t.optString("day").equals(today)){all++;if(t.optBoolean("done"))dn++;}}
    if(all>0){text(c,dn==all?"All "+all+" done today. Nice work, TJ.":dn+" of "+all+" done today",14,SOFT,false);ProgressBar pb=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);pb.setMax(all);pb.setProgress(dn);pb.setProgressTintList(ColorStateList.valueOf(PINK));pb.setProgressBackgroundTintList(ColorStateList.valueOf(BLUSH));LinearLayout.LayoutParams pl=new LinearLayout.LayoutParams(-1,d(8));pl.topMargin=d(6);pl.bottomMargin=d(10);c.addView(pb,pl);}
    LinearLayout qa=new LinearLayout(this);qa.setGravity(Gravity.CENTER_VERTICAL);qa.setPadding(d(14),0,d(6),0);qa.setBackground(edge(ROW,16,LINE));final String[] qv={""};
    EditText qe=new EditText(this);qe.setHint("Add a task for today");qe.setHintTextColor(SOFT);qe.setTextColor(INK);qe.setTextSize(15.5f);qe.setSingleLine(true);qe.setBackground(null);qe.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);qe.setContentDescription("New task");
    qe.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence x,int i,int j,int k){}public void onTextChanged(CharSequence x,int i,int j,int k){}public void afterTextChanged(Editable x){qv[0]=x.toString().trim();}});
    qa.addView(qe,new LinearLayout.LayoutParams(0,d(52),1));ImageView plus=icon(R.drawable.ic_add,0xFFFFFFFF,PINK,40,20);plus.setContentDescription("Quick add");qa.addView(plus,d(40),d(40));c.addView(qa,-1,-2);
    plus.setOnClickListener(new View.OnClickListener(){public void onClick(View v){if(qv[0].isEmpty()){task(a,null);return;}try{Books.addTask(a,qv[0],today,System.currentTimeMillis());}catch(JSONException e){}Day.tasks(HomeActivity.this,a);show(5);}});
    List<JSONObject> late=new ArrayList<JSONObject>(),tod=new ArrayList<JSONObject>(),tmr=new ArrayList<JSONObject>(),later=new ArrayList<JSONObject>(),done=new ArrayList<JSONObject>();
    for(int i=0;i<a.length();i++){JSONObject t=a.optJSONObject(i);if(t==null)continue;String dy=t.optString("day");if(t.optBoolean("done"))done.add(t);else if(dy.compareTo(today)<0)late.add(t);else if(dy.equals(today))tod.add(t);else if(dy.equals(tom))tmr.add(t);else later.add(t);}
    Comparator<JSONObject> ord=new Comparator<JSONObject>(){public int compare(JSONObject x,JSONObject y){int d=Boolean.compare(y.optBoolean("star"),x.optBoolean("star"));if(d!=0)return d;d=x.optString("day").compareTo(y.optString("day"));if(d!=0)return d;int ax=x.optInt("at",-1),ay=y.optInt("at",-1);d=Integer.compare(ax<0?9999:ax,ay<0?9999:ay);return d!=0?d:Integer.compare(x.optInt("id"),y.optInt("id"));}};
    Collections.sort(late,ord);Collections.sort(tod,ord);Collections.sort(tmr,ord);Collections.sort(later,ord);Collections.sort(done,new Comparator<JSONObject>(){public int compare(JSONObject x,JSONObject y){return Long.compare(y.optLong("doneAt"),x.optLong("doneAt"));}});
    if(late.isEmpty()&&tod.isEmpty()&&tmr.isEmpty()&&later.isEmpty())text(c,done.isEmpty()?"No tasks yet. Type one above, or tap the watch and say \u201cAdd a task: pay the bill tomorrow at 5\u201d.":"Nothing left to do.",14.5f,SOFT,false).setPadding(0,d(12),0,d(2));
    section(c,a,"Overdue",late,today,tom);section(c,a,"Today",tod,today,tom);section(c,a,"Tomorrow",tmr,today,tom);section(c,a,"Later",later,today,tom);section(c,a,"Done",done.subList(0,Math.min(5,done.size())),today,tom);
    if(!done.isEmpty())button(c,"Clear done tasks",false,new Do(){public void go(){for(int i=a.length()-1;i>=0;i--){JSONObject t=a.optJSONObject(i);if(t!=null&&t.optBoolean("done"))a.remove(i);}Day.tasks(HomeActivity.this,a);show(5);}});
    button(c,"Add a task",true,new Do(){public void go(){task(a,null);}});
    flagPlan(c,"Remind me until it's done","At its time or from 9 AM, until 10 PM. Unfinished tasks move to the next day.","say_tasks");toggle(c,"Show my tasks on the watch","A numbered list on the watch screen. Say \u201cdone 2\u201d to tick one.",p().getBoolean("taskWatch",true),new Set(){public void to(boolean v){p().edit().putBoolean("taskWatch",v).putString("boardText","").apply();if(v)Day.board(HomeActivity.this,true);else((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).cancel(55);}});final int[] ev={1,2,3,4};choose(c,"Repeat every",new String[]{"1 hour","2 hours","3 hours","4 hours"},Day.every(this)-1,new Pick(){public void at(int i){p().edit().putInt("taskEvery",ev[i]).apply();Day.plan(HomeActivity.this);}});
    c=card("Protocols");text(c,"One phrase, many actions. Say \u201cRun work protocol\u201d on the watch.",13.5f,SOFT,false);final JSONArray pr=Protocols.all(this);
    for(int i=0;i<pr.length();i++){final JSONObject o=pr.optJSONObject(i);final String nm=o.optString("name");LinearLayout r=new LinearLayout(this);r.setOrientation(LinearLayout.VERTICAL);r.setPadding(d(12),d(10),d(12),d(10));r.setBackground(new RippleDrawable(ColorStateList.valueOf(0x30FFFFFF),box(ROW,16),null));text(r,nm,16,INK,true);text(r,Protocols.describe(o),13.5f,SOFT,false);
      r.setOnClickListener(new View.OnClickListener(){public void onClick(View v){new AlertDialog.Builder(HomeActivity.this).setTitle(nm+" protocol").setMessage(Protocols.describe(o)).setPositiveButton("Run",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){startActivity(new Intent(HomeActivity.this,VoiceActivity.class).setAction("test").putExtra("protocol",nm));}}).setNegativeButton("Close",null).setNeutralButton("Delete",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){Protocols.remove(pr,nm);Protocols.save(HomeActivity.this,pr);show(5);}}).show();}});LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=d(8);c.addView(r,lp);}
    button(c,"Create a protocol",false,new Do(){public void go(){protocol();}});
    c=card("Morning briefing");flagPlan(c,"Speak it every morning","Weather, calendar and tasks","say_brief");final int bm=p().getInt("briefAt",480);button(c,"Time: "+clock(bm),false,new Do(){public void go(){new TimePickerDialog(HomeActivity.this,new TimePickerDialog.OnTimeSetListener(){public void onTimeSet(TimePicker v,int h,int m){p().edit().putInt("briefAt",h*60+m).apply();Day.plan(HomeActivity.this);show(5);}},bm/60,bm%60,false).show();}});button(c,"Hear it now",false,new Do(){public void go(){toast("Getting it ready");Day.briefNow(HomeActivity.this);}});
    c=card("Night recap");text(c,"At night the watch asks about your day. Tap it, say \u201cMy day\u201d and talk. On Sunday evening you hear your week.",13.5f,SOFT,false);
    flagPlan(c,"Ask about my day",null,"say_recap");final int rm=p().getInt("recapAt",22*60);button(c,"Time: "+clock(rm),false,new Do(){public void go(){new TimePickerDialog(HomeActivity.this,new TimePickerDialog.OnTimeSetListener(){public void onTimeSet(TimePicker v,int h,int m){p().edit().putInt("recapAt",h*60+m).apply();Day.plan(HomeActivity.this);show(5);}},rm/60,rm%60,false).show();}});
    flagPlan(c,"Sunday summary of my week","Sunday at 8 PM","say_week");final int nr=Mind.recaps(this).length();text(c,nr==0?"No days saved yet.":nr+(nr==1?" day saved":" days saved"),13,SOFT,false).setPadding(0,d(8),0,0);
    button(c,"Hear my week now",false,new Do(){public void go(){toast("Getting it ready");Mind.weekNow(HomeActivity.this);}});
    c=card("Remembered");final JSONArray mm=Mind.mem(this);if(mm.length()==0)text(c,"Nothing yet. Tap the watch and say \u201cRemember, my locker code is 4512\u201d. Later ask \u201cWhat's my locker code?\u201d",14,SOFT,false);
    for(int i=mm.length()-1;i>=Math.max(0,mm.length()-12);i--){final JSONObject o=mm.optJSONObject(i);line(c,o.optString("text"),Mind.day(o.optLong("t")),new Do(){public void go(){for(int k=0;k<mm.length();k++)if(mm.optJSONObject(k)==o){mm.remove(k);break;}Mind.mem(HomeActivity.this,mm);show(5);}});}
    c=card("Calendar");flagPlan(c,"Tell me before an event",null,"say_events");final int[] em={5,10,15,30,60};int es=2;for(int i=0;i<5;i++)if(em[i]==p().getInt("eventMin",15))es=i;choose(c,"How early",new String[]{"5 minutes","10 minutes","15 minutes","30 minutes","1 hour"},es,new Pick(){public void at(int i){p().edit().putInt("eventMin",em[i]).apply();Day.plan(HomeActivity.this);}});
    if(!has("READ_CALENDAR"))text(c,"Allow the calendar on the Home tab.",13.5f,PINK,false);else{long n=System.currentTimeMillis();List<String> e=Day.lines(this,n,Books.at(n,1,0));text(c,e.isEmpty()?"Nothing more today":android.text.TextUtils.join("\n",e),14.5f,SOFT,false).setPadding(0,d(6),0,0);}
  }
  private void protocol(){
    if(!Store.ready(this)){toast("Add your AI key first");return;}LinearLayout f=new LinearLayout(this);f.setOrientation(LinearLayout.VERTICAL);f.setPadding(d(22),d(8),d(22),0);final String[] v={""};
    text(f,"Example: Night protocol: alerts off, volume 10, alarm at 6 AM, and tell me tomorrow's weather",13.5f,SOFT,false);field(f,"Its name and what it should do","",InputType.TYPE_TEXT_FLAG_CAP_SENTENCES,new Txt(){public void is(String s){v[0]=s;}});
    new AlertDialog.Builder(this).setTitle("Create a protocol").setView(f).setNegativeButton("Cancel",null).setPositiveButton("Create",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){if(v[0].isEmpty()){toast("Describe it first");return;}toast("Building it…");
      new Thread(){public void run(){String m;try{Brain.Reply r=new Brain(Store.base(HomeActivity.this),Store.key(HomeActivity.this),Store.model(HomeActivity.this),Store.fast(HomeActivity.this)).decide(Brain.rules(new Date().toString(),"","","",false),new ArrayList<String[]>(),"Use protocol_save to create this protocol: "+v[0],null);JSONArray a=Protocols.all(HomeActivity.this);if(Protocols.put(a,r.value,r.steps)>0){Protocols.save(HomeActivity.this,a);m="Protocol saved";}else m="I couldn't turn that into steps. Try describing it more simply.";}catch(Exception e){m=e instanceof java.io.IOException&&e.getMessage()!=null&&e.getMessage().length()<90?e.getMessage():"That didn't work. Check your internet.";}
        final String s=m;runOnUiThread(new Runnable(){public void run(){if(isFinishing()||isDestroyed())return;toast(s);if(tab==5)show(5);}});}}.start();}}).show();
  }
  private static String clock(int m){return Books.clock(m);}
  private void section(LinearLayout c,JSONArray a,String name,List<JSONObject> l,String today,String tom){if(l.isEmpty())return;
    TextView h=text(c,name.toUpperCase(Locale.US)+"  \u00B7  "+l.size(),12,name.equals("Overdue")?PINK:SOFT,true);h.setPadding(d(2),d(16),0,d(2));
    for(JSONObject t:l){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=d(6);c.addView(taskRow(a,t,today,tom),lp);}}
  private View taskRow(final JSONArray a,final JSONObject t,String today,String tom){final boolean dn=t.optBoolean("done"),st=t.optBoolean("star");final String tx=t.optString("text");
    LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER_VERTICAL);r.setMinimumHeight(d(60));r.setPadding(d(12),d(8),d(4),d(8));r.setBackground(new RippleDrawable(ColorStateList.valueOf(TAP),edge(dn?ROW:CARD,16,st&&!dn?ROSE:LINE),null));r.setContentDescription("Task: "+tx);
    TextView k=new TextView(this);k.setGravity(Gravity.CENTER);k.setText(dn?"\u2713":"");k.setTextColor(0xFFFFFFFF);k.setTextSize(15);k.setTypeface(Typeface.create("sans-serif-medium",0));k.setBackground(dn?box(PINK,14):edge(CARD,14,ROSE));k.setContentDescription((dn?"Not done: ":"Done: ")+tx);
    k.setOnClickListener(new View.OnClickListener(){public void onClick(View v){try{t.put("done",!dn);if(!dn)t.put("doneAt",System.currentTimeMillis());}catch(JSONException e){}Day.tasks(HomeActivity.this,a);show(5);}});
    LinearLayout.LayoutParams kl=new LinearLayout.LayoutParams(d(28),d(28));kl.rightMargin=d(12);r.addView(k,kl);
    LinearLayout x=new LinearLayout(this);x.setOrientation(LinearLayout.VERTICAL);TextView n=text(x,tx,15.5f,dn?SOFT:INK,false);if(dn)n.setPaintFlags(n.getPaintFlags()|Paint.STRIKE_THRU_TEXT_FLAG);
    String m=when(t,today,tom);if(!m.isEmpty())text(x,m,12.5f,!dn&&(t.optString("day").compareTo(today)<0||t.has("from"))?PINK:SOFT,false).setPadding(0,d(2),0,0);r.addView(x,new LinearLayout.LayoutParams(0,-2,1));
    TextView s=new TextView(this);s.setText(st?"\u2605":"\u2606");s.setTextSize(22);s.setTextColor(st?YELLOW:0xFFCFC8C5);s.setGravity(Gravity.CENTER);s.setContentDescription((st?"Not important: ":"Important: ")+tx);
    s.setOnClickListener(new View.OnClickListener(){public void onClick(View v){try{if(st)t.remove("star");else t.put("star",true);}catch(JSONException e){}Day.tasks(HomeActivity.this,a);show(5);}});r.addView(s,d(44),d(44));
    r.setOnClickListener(new View.OnClickListener(){public void onClick(View v){task(a,t);}});return r;}
  private String when(JSONObject t,String today,String tom){String dy=t.optString("day");int m=t.optInt("at",-1);String tm=m>=0?Books.clock(m):"",day=dy.equals(today)?"Today":dy.equals(tom)?"Tomorrow":pretty(dy);
    if(!t.optBoolean("done")&&dy.compareTo(today)<0)return "Since "+day+(tm.isEmpty()?"":", "+tm);
    if(!t.optBoolean("done")&&dy.equals(today)&&t.has("from"))return "Carried over from "+pretty(t.optString("from"))+(tm.isEmpty()?"":", "+tm);if(!t.optBoolean("done")&&(dy.equals(today)||dy.equals(tom)))return tm;return day+(tm.isEmpty()?"":", "+tm);}
  private static String pretty(String d){try{return new java.text.SimpleDateFormat("EEE d MMM",Locale.ENGLISH).format(new java.text.SimpleDateFormat("yyyy-MM-dd",Locale.US).parse(d));}catch(java.text.ParseException e){return d;}}
  private void task(final JSONArray a,final JSONObject t){
    LinearLayout f=new LinearLayout(this);f.setOrientation(LinearLayout.VERTICAL);f.setPadding(d(22),d(8),d(22),0);final String today=Day.today(),tom=Books.ymd(Books.at(System.currentTimeMillis(),1,12));
    final String[] v={t==null?"":t.optString("text"),t==null?today:t.optString("day")};final int[] at={t==null?-1:t.optInt("at",-1)};final boolean[] star={t!=null&&t.optBoolean("star")};
    field(f,"Task",v[0],InputType.TYPE_TEXT_FLAG_CAP_SENTENCES,new Txt(){public void is(String s){v[0]=s;}});
    text(f,"Day",13,SOFT,false).setPadding(0,d(12),0,d(6));LinearLayout chips=new LinearLayout(this);f.addView(chips,-1,-2);final TextView[] ch=new TextView[3];final String[] names={"Today","Tomorrow","Pick a date"};
    final Runnable paint=new Runnable(){public void run(){boolean a0=v[1].equals(today),a1=v[1].equals(tom);for(int i=0;i<3;i++){boolean on=i==0?a0:i==1?a1:!a0&&!a1;ch[i].setTextColor(on?0xFFFFFFFF:INK);ch[i].setBackground(on?box(PINK,18):edge(CARD,18,LINE));}ch[2].setText(!a0&&!a1?pretty(v[1]):names[2]);}};
    for(int i=0;i<3;i++){final int k=i;TextView b=new TextView(this);b.setText(names[i]);b.setTextSize(14);b.setGravity(Gravity.CENTER);b.setPadding(d(14),0,d(14),0);b.setContentDescription("Day: "+names[i]);ch[i]=b;
      b.setOnClickListener(new View.OnClickListener(){public void onClick(View w){if(k==0)v[1]=today;else if(k==1)v[1]=tom;else{String[] q=v[1].split("-");new DatePickerDialog(HomeActivity.this,new DatePickerDialog.OnDateSetListener(){public void onDateSet(DatePicker p,int y,int m,int d2){v[1]=String.format(Locale.US,"%04d-%02d-%02d",y,m+1,d2);paint.run();}},Integer.parseInt(q[0]),Integer.parseInt(q[1])-1,Integer.parseInt(q[2])).show();}paint.run();}});
      LinearLayout.LayoutParams bl=new LinearLayout.LayoutParams(-2,d(38));bl.rightMargin=d(8);chips.addView(b,bl);}
    paint.run();text(f,"Time",13,SOFT,false).setPadding(0,d(12),0,0);final TextView[] tb={null};
    final Runnable pick=new Runnable(){public void run(){new TimePickerDialog(HomeActivity.this,new TimePickerDialog.OnTimeSetListener(){public void onTimeSet(TimePicker w,int hh,int mm){at[0]=hh*60+mm;tb[0].setText(Books.clock(at[0]));}},at[0]<0?9:at[0]/60,at[0]<0?0:at[0]%60,false).show();}};
    tb[0]=button(f,at[0]<0?"Add a time":Books.clock(at[0]),false,new Do(){public void go(){if(at[0]<0){pick.run();return;}new AlertDialog.Builder(HomeActivity.this).setItems(new String[]{"Change the time","No time"},new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){if(w==0)pick.run();else{at[0]=-1;tb[0].setText("Add a time");}}}).show();}});
    toggle(f,"Important","Shows first, with a star",star[0],new Set(){public void to(boolean b){star[0]=b;}});
    AlertDialog.Builder g=new AlertDialog.Builder(this).setTitle(t==null?"Add a task":"Edit task").setView(f).setNegativeButton("Cancel",null).setPositiveButton("Save",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){if(v[0].isEmpty()){toast("Write the task first");return;}
      try{if(t==null)Books.addTask(a,v[0],v[1],System.currentTimeMillis(),at[0],star[0]);else{boolean moved=!t.optString("day").equals(v[1])||t.optInt("at",-1)!=at[0];t.put("text",v[0]).put("day",v[1]);if(star[0])t.put("star",true);else t.remove("star");if(at[0]>=0)t.put("at",at[0]);else t.remove("at");if(moved)t.put("said",System.currentTimeMillis());}}catch(JSONException e){}Day.tasks(HomeActivity.this,a);show(5);}});
    if(t!=null)g.setNeutralButton("Delete",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){for(int i=0;i<a.length();i++)if(a.optJSONObject(i)==t){a.remove(i);break;}Day.tasks(HomeActivity.this,a);show(5);}});g.show();
  }

  // ---- Body
  private String ago(long t){int m=(int)Math.max(0,(Guard.now()-t)/60000);return m<1?"just now":m<60?m+" min ago":m<1440?m/60+" h ago":m/1440+" days ago";}
  private void fact(ViewGroup c,String k,String v,String sub){LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER_VERTICAL);r.setMinimumHeight(d(48));LinearLayout x=new LinearLayout(this);x.setOrientation(LinearLayout.VERTICAL);text(x,k,15,INK,false);if(sub!=null)text(x,sub,12.5f,SOFT,false);r.addView(x,new LinearLayout.LayoutParams(0,-2,1));TextView t=new TextView(this);t.setText(v);t.setTextSize(18);t.setTextColor(PINK);t.setTypeface(Typeface.create("sans-serif-medium",0));r.addView(t);c.addView(r,-1,-2);}
  private void sync(){Guard.load(this,8,new Runnable(){public void run(){if(isFinishing()||isDestroyed())return;if(tab==6){int y=scroll.getScrollY();show(6);final int k=y;scroll.post(new Runnable(){public void run(){scroll.scrollTo(0,k);}});}}});}
  private void healthAsk(){List<String> q=new ArrayList<String>();for(String s:Guard.ASK)if(!Guard.may(this,s))q.add("android.permission.health."+s);if(!q.isEmpty())requestPermissions(q.toArray(new String[0]),3);}
  private void bodyTab(){
    final boolean on=Guard.on(this);Body.Snap s=Guard.snap;boolean read=Guard.canRead(this);if(on&&read&&(s==null||Guard.now()-s.at>90000)){sync();}
    LinearLayout c=card(null);int n=Guard.today(this),g=Guard.goal(this);text(c,String.format(Locale.US,"%,d",n),40,PINK,true);text(c,n>=g?"steps today. Goal done!":"steps today, "+String.format(Locale.US,"%,d",g-n)+" to go",14.5f,SOFT,false);
    ProgressBar b=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);b.setMax(g);b.setProgress(Math.min(n,g));b.setProgressTintList(ColorStateList.valueOf(PINK));LinearLayout.LayoutParams bl=new LinearLayout.LayoutParams(-1,d(14));bl.topMargin=d(8);c.addView(b,bl);
    boolean more=!Guard.canSense(this)||Build.VERSION.SDK_INT>=34&&(!read||!Guard.may(this,"READ_HEALTH_DATA_IN_BACKGROUND"));
    if(more){c=card("Set up Guardian");
      if(!Guard.canSense(this))step(c,"Physical activity","So the phone can count steps and notice a walk","Allow activity",new Do(){public void go(){requestPermissions(new String[]{"android.permission.ACTIVITY_RECOGNITION"},4);}});
      if(Build.VERSION.SDK_INT>=34&&!read){step(c,"Watch health data","Heart rate, steps, sleep and oxygen that GloryFit shares. Read only. Choose Allow all.","Allow health data",new Do(){public void go(){healthAsk();}});button(c,"Open Health Connect",false,new Do(){public void go(){open("android.health.connect.action.HEALTH_HOME_SETTINGS",false);}});}
      else if(Build.VERSION.SDK_INT>=34&&!Guard.may(this,"READ_HEALTH_DATA_IN_BACKGROUND"))step(c,"Check in the background","Needed for heart rate alerts while the app is closed","Allow in background",new Do(){public void go(){requestPermissions(new String[]{"android.permission.health.READ_HEALTH_DATA_IN_BACKGROUND"},3);}});
    }
    c=card("From your watch");
    if(Build.VERSION.SDK_INT<34)text(c,"This needs Android 14 or newer. Steps and walks still work.",14.5f,SOFT,false);else if(!read)text(c,"Allow health data above to see your heart rate, sleep and oxygen.",14.5f,SOFT,false);else if(s==null)text(c,"Reading\u2026",14.5f,SOFT,false);
    else{long t=Guard.now(),m=Guard.midnight();List<long[]> w=Guard.walkTimes(this);long[] h=Body.last(s.heart),o=Body.last(s.oxygen);
      if(h==null)fact(c,"Heart rate","No data",null);else{fact(c,"Heart rate",h[1]+" bpm",ago(h[0]));int r=Body.resting(s,w,t-Body.DAY,t);if(r>0)fact(c,"At rest, last 24 hours",r+" bpm",null);
        if(h[0]>=t-Body.DAY){SparkView v=new SparkView(this,s.heart,t-Body.DAY,t);v.setContentDescription("Heart rate over the last 24 hours");c.addView(v,-1,d(90));text(c,"Last 24 hours",12.5f,SOFT,false);}}
      int sl=Body.sleepMinutes(s,m-6*3600000L,t);fact(c,"Sleep last night",sl<30?"No data":sl/60+" h "+sl%60+" min",null);fact(c,"Oxygen",o==null?"No data":Math.round(o[1]/10.0)+"%",o==null?null:ago(o[0]));
      if(s.heart.isEmpty()&&s.sleep.isEmpty())text(c,"Nothing has arrived yet. In GloryFit, turn on Health Connect in its settings and allow everything, then pull down to sync.",13.5f,PINK,false).setPadding(0,d(6),0,0);
      if(!s.problem.isEmpty())text(c,s.problem.equals("permission")?"Android did not allow part of this. Open Health Connect and allow Wrist AI.":"Part of the data could not be read. Try again in a minute.",13.5f,PINK,false).setPadding(0,d(6),0,0);
      button(c,"Check now",false,new Do(){public void go(){toast("Checking\u2026");sync();}});
      Object[][] pl=Guard.places(this,s);if(pl.length>0){c=card("Heart rate by place");for(Object[] x:pl)fact(c,(String)x[0],x[1]+" bpm",null);text(c,"Average while awake and not walking, last 7 days.",12.5f,SOFT,false);}}
    c=card("Around you");int aq=p().getInt("aqi",-1);long at=p().getLong("aqiAt",0);fact(c,"Air quality",aq<0||Guard.now()-at>6*3600000L?"Not known yet":""+aq,aq<0?null:Body.airName(aq)+", "+ago(at));text(c,"US index. Data: Open-Meteo and CAMS.",12.5f,SOFT,false);
    c=card("Your walks");JSONArray a=Guard.walks(this);if(a.length()==0)text(c,"Just start walking with the phone on you. After about 3 minutes I notice by myself.",14.5f,SOFT,false);
    for(int i=a.length()-1;i>=Math.max(0,a.length()-5);i--){JSONObject w=a.optJSONObject(i);double km=w.optDouble("m")/1000;fact(c,String.format(Locale.US,"%.2f km",km),w.optInt("min")+" min",new java.text.SimpleDateFormat("EEE d MMM, h:mm a",Locale.ENGLISH).format(new Date(w.optLong("s"))));}
    c=card("Guardian");toggle(c,"Guardian on","Everything on this page",on,new Set(){public void to(boolean v){p().edit().putBoolean("guard",v).apply();Hub.guard();Guard.plan(HomeActivity.this);show(6);}});
    if(on){flag(c,"Walk coach","Speaks when you start, every kilometre, and at the end","say_walk",true);flag(c,"Warn me about bad air",null,"say_air",true);flag(c,"Suggest a walk","Once a day, 4 to 8 PM, only in good weather and clean air","say_smart",true);flag(c,"Tell me when I reach my goal",null,"say_goal",true);
      final int[] gs={5000,6000,8000,10000,12000};int gi=2;for(int i=0;i<5;i++)if(gs[i]==g)gi=i;choose(c,"Daily goal",new String[]{"5,000 steps","6,000 steps","8,000 steps","10,000 steps","12,000 steps"},gi,new Pick(){public void at(int i){p().edit().putInt("goal",gs[i]).apply();show(6);}});
      flag(c,"Sitting too long","9 AM to 10 PM","say_sit",true);final int[] sm={60,90,120,180};int si=2;for(int i=0;i<4;i++)if(sm[i]==p().getInt("sitMin",120))si=i;choose(c,"Remind me after",new String[]{"1 hour","1.5 hours","2 hours","3 hours"},si,new Pick(){public void at(int i){p().edit().putInt("sitMin",sm[i]).apply();}});
      flag(c,"Body report in the morning briefing","Sleep, heart rate and yesterday's steps. People near the watch can hear it.","say_body",true);
      c=card("Heart rate alert");flag(c,"Tell me when it stays high at rest","At least 8 minutes, while you are not walking, 8 AM to 11 PM","say_heart",true);
      final int[] hm={100,110,120,130};int hi=1;for(int i=0;i<4;i++)if(hm[i]==Guard.limit(this))hi=i;choose(c,"Alert me at",new String[]{"100 bpm","110 bpm","120 bpm","130 bpm"},hi,new Pick(){public void at(int i){p().edit().putInt("heartMax",hm[i]).apply();}});
      toggle(c,"Safety check","Also asks \u201cAre you okay?\u201d. If you don't tap the watch, unlock the phone or press I'm okay within 6 minutes, it texts your location to your emergency contacts.",p().getBoolean("safety",false),new Set(){public void to(boolean v){String bad=v?Sos.problem(HomeActivity.this):null;if(bad!=null){toast(bad);show(6);return;}p().edit().putBoolean("safety",v).apply();if(!v)Guard.alive(HomeActivity.this);}});
      button(c,"Hear the alert",false,new Do(){public void go(){Hub.say(HomeActivity.this,Body.heartHigh(new long[]{118,12},Store.urdu(HomeActivity.this)),Hub.TEST);}});
      text(c,"This is not a medical device. Readings come from the watch and can be wrong or late, because GloryFit only shares them when it syncs. For chest pain, fainting or trouble breathing, get help at once.",13,SOFT,false).setPadding(0,d(8),0,0);}
    c=card("Privacy");text(c,"Your health numbers stay on this phone. Wrist AI only reads them, never changes them, and never sends them to the AI. If you ask about them by voice, the AI hears your question, and the phone answers it by itself.",13.5f,SOFT,false);
  }

  // ---- Azan
  private void azan(){
    LinearLayout c=card("Azan alerts");
    toggle(c,"Tell me when each prayer starts","A soft bell, then \u201cTJ, it's time for Asr\u201d",p().getBoolean("azan",true),new Set(){public void to(boolean v){p().edit().putBoolean("azan",v).apply();Prayer.schedule(HomeActivity.this);}});
    flag(c,"Also on the phone speaker","As well as the watch","azanPhone",false);
    button(c,"Hear it now",false,new Do(){public void go(){Hub.say(HomeActivity.this,Lines.prayer(3,false,Store.urdu(HomeActivity.this)),Hub.AZAN);}});
    c=card("Today");
    if(!Prayer.hasPlace(this)){text(c,"Allow location on the Home tab to see today's times.",14.5f,SOFT,false);}
    else{long[] t=Prayer.day(this,0),n=Prayer.next(this,false);for(final int i:Prayer.FIVE)toggle(c,Lines.PRAYER[i]+"    "+Prayer.clock(t[i]),n!=null&&n[0]==i&&n[1]==t[i]?"Next":null,Prayer.on(this,i),new Set(){public void to(boolean v){p().edit().putBoolean("pray"+i,v).apply();Prayer.schedule(HomeActivity.this);}});text(c,"Sunrise "+Prayer.clock(t[1])+". Your mosque may differ by a few minutes.",13,SOFT,false).setPadding(0,d(6),0,0);}
    c=card("Calculation");final Do again=new Do(){public void go(){Prayer.schedule(HomeActivity.this);show(1);}};
    choose(c,"Asr",new String[]{"Hanafi","Shafi, Maliki, Hanbali"},p().getBoolean("hanafi",true)?0:1,new Pick(){public void at(int i){p().edit().putBoolean("hanafi",i==0).apply();again.go();}});
    choose(c,"Method for Fajr and Isha",PrayerCalc.METHOD,p().getInt("method",0),new Pick(){public void at(int i){p().edit().putInt("method",i).apply();again.go();}});
  }

  // ---- Places
  private void places(){
    LinearLayout c=card("Where you are");text(c,here(),20,PINK,true);long at=p().getLong("locAt",0);if(at>0)text(c,"Location updated "+Math.max(0,(System.currentTimeMillis()-at)/60000)+" minutes ago",13,SOFT,false);
    button(c,"Name this place",true,new Do(){public void go(){edit(null);}});text(c,"Or tap the watch and say \u201cSave this place as Office\u201d.",13,SOFT,false).setPadding(0,d(8),0,0);
    c=card("Place reminders");text(c,"Spoken once when you leave or reach a saved place. Or say \u201cRemind me to take the charger when I leave home\u201d.",13.5f,SOFT,false);final JSONArray pr=Mind.rem(this);
    for(int i=0;i<pr.length();i++){final JSONObject o=pr.optJSONObject(i);line(c,o.optString("text"),(o.optBoolean("leave")?"When I leave ":"When I reach ")+o.optString("name"),new Do(){public void go(){for(int k=0;k<pr.length();k++)if(pr.optJSONObject(k)==o){pr.remove(k);break;}Mind.rem(HomeActivity.this,pr);show(2);}});}
    button(c,"Add a place reminder",pr.length()==0,new Do(){public void go(){placeRem();}});
    c=card("Alerts");flag(c,"Speak when I arrive","And read your reminder for that place","places",true);flag(c,"Ask me about new places","After about 10 minutes in one spot, once per place","askNew",true);flag(c,"Welcome-home summary","Tasks left, next event, rain and project problems when you reach Home","homeSummary",true);flag(c,"Tell me if I leave my watch behind","A phone notification when the watch disconnects away from Home","leftBehind",true);
    final JSONArray a=Store.places(this);c=card("Saved places");if(a.length()==0)text(c,"None yet. Name your home first, then your office.",14.5f,SOFT,false);
    for(int i=0;i<a.length();i++){final JSONObject o=a.optJSONObject(i);LinearLayout r=new LinearLayout(this);r.setOrientation(LinearLayout.VERTICAL);r.setPadding(d(12),d(10),d(12),d(10));r.setBackground(new RippleDrawable(ColorStateList.valueOf(0x30FFFFFF),box(ROW,16),null));text(r,o.optString("name"),16,INK,true);text(r,o.optString("note").isEmpty()?"No reminder. Tap to add one.":"\u201c"+o.optString("note")+"\u201d",13.5f,SOFT,false);r.setOnClickListener(new View.OnClickListener(){public void onClick(View v){edit(o);}});LinearLayout.LayoutParams l=new LinearLayout.LayoutParams(-1,-2);l.topMargin=d(8);c.addView(r,l);}
  }
  private void line(ViewGroup c,String title,String sub,final Do del){LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER_VERTICAL);r.setPadding(d(12),d(8),d(4),d(8));r.setBackground(edge(ROW,14,LINE));r.setMinimumHeight(d(52));
    LinearLayout x=new LinearLayout(this);x.setOrientation(LinearLayout.VERTICAL);text(x,title,15,INK,false);if(sub!=null)text(x,sub,12.5f,SOFT,false);r.addView(x,new LinearLayout.LayoutParams(0,-2,1));
    TextView k=new TextView(this);k.setText("\u2715");k.setTextSize(16);k.setTextColor(SOFT);k.setGravity(Gravity.CENTER);k.setContentDescription("Delete: "+title);k.setOnClickListener(new View.OnClickListener(){public void onClick(View v){del.go();}});r.addView(k,d(44),d(44));
    LinearLayout.LayoutParams l=new LinearLayout.LayoutParams(-1,-2);l.topMargin=d(6);c.addView(r,l);}
  private void placeRem(){final JSONArray ps=Store.places(this);if(ps.length()==0){toast("Save a place first, such as Home");return;}
    LinearLayout f=new LinearLayout(this);f.setOrientation(LinearLayout.VERTICAL);f.setPadding(d(22),d(8),d(22),0);final String[] v={""};final int[] at={0,0};String[] names=new String[ps.length()];for(int i=0;i<ps.length();i++)names[i]=ps.optJSONObject(i).optString("name");
    field(f,"Remind me to",v[0],InputType.TYPE_TEXT_FLAG_CAP_SENTENCES,new Txt(){public void is(String s){v[0]=s;}});
    choose(f,"When I",new String[]{"Leave","Reach"},0,new Pick(){public void at(int i){at[0]=i;}});choose(f,"Place",names,0,new Pick(){public void at(int i){at[1]=i;}});
    new AlertDialog.Builder(this).setTitle("Place reminder").setView(f).setNegativeButton("Cancel",null).setPositiveButton("Save",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){if(v[0].isEmpty()){toast("Write the reminder first");return;}
      JSONArray a=Mind.rem(HomeActivity.this);try{Mind.addRem(a,v[0],ps.optJSONObject(at[1]),at[0]==0,System.currentTimeMillis());}catch(JSONException e){}Mind.rem(HomeActivity.this,a);show(2);}}).show();}
  private void edit(final JSONObject o){
    LinearLayout f=new LinearLayout(this);f.setOrientation(LinearLayout.VERTICAL);f.setPadding(d(22),d(8),d(22),0);final String[] v={o==null?"":o.optString("name"),o==null?"":o.optString("note")};
    field(f,"Name",v[0],InputType.TYPE_TEXT_FLAG_CAP_WORDS,new Txt(){public void is(String s){v[0]=s;}});field(f,"Say this when I arrive (optional)",v[1],InputType.TYPE_TEXT_FLAG_CAP_SENTENCES,new Txt(){public void is(String s){v[1]=s;}});
    AlertDialog.Builder b=new AlertDialog.Builder(this).setTitle(o==null?"Name this place":"Edit place").setView(f).setNegativeButton("Cancel",null).setPositiveButton("Save",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){
      if(v[0].isEmpty()){toast("Give it a name");return;}
      if(o==null){String bad=Store.savePlace(HomeActivity.this,v[0],v[1]);toast(bad==null?"Saved":bad);}else change(o,v[0],v[1]);show(2);}});
    if(o!=null)b.setNeutralButton("Delete",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){change(o,null,null);show(2);}});b.show();
  }
  private void change(JSONObject o,String name,String note){try{JSONArray a=Store.places(this),n=new JSONArray();for(int i=0;i<a.length();i++){JSONObject x=a.getJSONObject(i);if(x.optString("id").equals(o.optString("id"))){if(name==null)continue;x.put("name",name).put("note",note);}n.put(x);}Store.places(this,n);}catch(JSONException e){}}

  /** Shut down the PC from the phone, or cancel it. Shutting down always asks first. */
  private void pcPower(final String w){if(p().getString("pcHost","").isEmpty()||p().getString("pcKey","").isEmpty()){toast("Enter the PC address and key first");return;}
    final Runnable go=new Runnable(){public void run(){toast("Calling your PC…");new Thread(){public void run(){final String[] r=Pc.power(getApplicationContext(),w);Store.log(HomeActivity.this,"PC "+w+(r[1].isEmpty()?" failed: "+r[0]:" sent from the phone"));runOnUiThread(new Runnable(){public void run(){toast(r[0]);}});}}.start();}};
    if(w.equals("cancel"))go.run();else new AlertDialog.Builder(this).setTitle("Shut down PC").setMessage(Pc.powerAsk(w)).setNegativeButton("No",null).setPositiveButton("Yes",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int j){go.run();}}).show();}
  // ---- Voice
  private void hear(boolean ur){if(!ttsReady){toast("The voice engine is still starting");return;}String t=ur?"السلام علیکم ٹی جے، میں آپ کی گھڑی کی آواز ہوں۔":"Hello TJ, this is how I sound on your watch.";if(!Speech.apply(this,tts,t)){toast("No "+(ur?"Urdu":"English")+" voice on this phone");return;}if(Hub.talking()){toast("The watch is speaking an alert. Try the voice again in a moment.");return;}Hub.hold=android.os.SystemClock.elapsedRealtime()+6000;tts.speak(t,TextToSpeech.QUEUE_FLUSH,null,"hear");}
  /** One voice to tap: a round badge, its name and accent, and a tick when it is the one in use. */
  private void voiceRow(ViewGroup c,String name,String about,int g,boolean on,final Do r){
    LinearLayout w=new LinearLayout(this);w.setGravity(Gravity.CENTER_VERTICAL);w.setPadding(d(12),d(10),d(14),d(10));w.setMinimumHeight(d(60));
    w.setBackground(new RippleDrawable(ColorStateList.valueOf(0x30FFFFFF),on?edge(SEL,16,PINK):box(ROW,16),null));w.setContentDescription("Voice: "+name);
    TextView b=new TextView(this);b.setText(name.substring(0,1));b.setTextSize(17);b.setTextColor(0xFFFFFFFF);b.setGravity(Gravity.CENTER);b.setTypeface(Typeface.create("sans-serif-medium",0));
    b.setBackground(g==Speech.FEMALE?box(PINK,20):g==Speech.MALE?box(VIOLET,20):box(0xFF6E6A6B,20));w.addView(b,d(40),d(40));
    LinearLayout x=new LinearLayout(this);x.setOrientation(LinearLayout.VERTICAL);x.setPadding(d(12),0,d(8),0);text(x,name,16,INK,true);if(about!=null)text(x,about,13,SOFT,false);w.addView(x,new LinearLayout.LayoutParams(0,-2,1));
    TextView t=new TextView(this);t.setText(on?"\u2713":"\u25B6");t.setTextSize(on?20:15);t.setTextColor(on?PINK:SOFT);w.addView(t);
    w.setOnClickListener(new View.OnClickListener(){public void onClick(View v){r.go();}});LinearLayout.LayoutParams l=new LinearLayout.LayoutParams(-1,-2);l.topMargin=d(8);c.addView(w,l);
  }
  private void pick(ViewGroup c,final boolean ur){
    final String key=ur?"voiceUr":"voiceEn";final String now=p().getString(key,"");final List<Voice> v=Speech.choices(tts,ur);
    if(v.isEmpty()){text(c,ur?"No Urdu voice on this phone yet. Tap Get more voices and download Urdu.":"No English voice found.",14,SOFT,false);return;}
    voiceRow(c,"Phone default","Whatever your phone normally uses",Speech.OTHER,now.isEmpty(),new Do(){public void go(){save(key,"");show(3);hear(ur);}});
    int last=-1,n=0;for(final Voice x:v){int g=Speech.gender(x.getName());n++;
      if(g!=last){last=g;text(c,g==Speech.FEMALE?"Female":g==Speech.MALE?"Male":"Other voices",13,PINK,true).setPadding(d(2),d(14),0,0);}
      voiceRow(c,Speech.nick(x.getName(),n),Speech.about(x),g,!now.isEmpty()&&Speech.same(now,x.getName()),new Do(){public void go(){save(key,x.getName());show(3);hear(ur);}});}
  }
  private void voice(){
    LinearLayout c=card("Watch voice");text(c,"Tap a voice to hear it. Your pick is used for everything the watch says.",13.5f,SOFT,false);if(!ttsReady)text(c,"Loading voices…",14.5f,SOFT,false);else pick(c,false);
    c=card("Urdu voice");if(!ttsReady)text(c,"Loading voices…",14.5f,SOFT,false);else pick(c,true);
    c=card("Speed and pitch");slide(c,"Speed","rate");slide(c,"Pitch","pitch");text(c,"Voices that need internet start a little slower.",13,SOFT,false);button(c,"Get more voices",false,new Do(){public void go(){open("com.android.settings.TTS_SETTINGS",false);}});
    c=card("While I listen");flag(c,"Show the screen on the phone","Off: everything happens in the background, nothing appears on the phone","showSession",false);
    c=card("Personality");choose(c,"How it talks",new String[]{"Friendly","Butler: calm, precise, dry wit"},Store.butler(this)?1:0,new Pick(){public void at(int i){p().edit().putBoolean("butler",i==1).remove("greet").apply();show(3);}});
    c=card("What it says");choose(c,"Language for alerts",new String[]{"Urdu","English"},Store.urdu(this)?0:1,new Pick(){public void at(int i){p().edit().putBoolean("alertsUrdu",i==0).apply();}});
    field(c,"When it is ready to listen (empty for beep only)","greet",Store.greet(this),InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);flag(c,"Talk while thinking","\u201cOne second, TJ\u201d","fill",true);
  }

  // ---- Settings
  private void settings(){
    LinearLayout g=group("Assistant");
    row(g,R.drawable.row_voice,"Voice","Voice, speed and personality",3);
    int sel=3;for(int i=0;i<Store.URLS.length;i++)if(Store.URLS[i].equals(Store.base(this)))sel=i;
    row(g,R.drawable.row_ai,"AI",Store.ready(this)?Store.NAMES[sel]+" \u00B7 ready":"Add your API key",11);
    row(g,R.drawable.row_mic,"Listening","Pause, speech language, weather city",12);
    g=group("Alerts");
    row(g,R.drawable.row_bell,"Spoken alerts",p().getBoolean("hub",true)?"Calls, messages, weather, rides":"Off",13);
    row(g,R.drawable.row_moon,"Prayer times",p().getBoolean("azan",true)?(p().getBoolean("hanafi",true)?"On \u00B7 Hanafi":"On"):"Off",1);
    row(g,R.drawable.row_cloud,"Projects",Cloud.on(this)?"Vercel, Railway and GitHub \u00B7 on":"Add a token to start",15);
    g=group("Safety and devices");
    int sn=Sos.numbers(this).size();row(g,R.drawable.ic_shield,"Emergency",sn==0?"No numbers yet":sn==1?"1 number":sn+" numbers",17);
    row(g,R.drawable.ic_pc,"Your PC",p().getString("pcHost","").isEmpty()?"Not set up":"Shut down from the watch",16);
    g=group("App");
    String vn=Updater.name(this);row(g,R.drawable.ic_info,"About and help",(vn==null?"":"Version "+vn+" \u00B7 ")+"updates, diagnostics, log",18);
  }
  private void aiPage(){
    LinearLayout c=card("Your AI");int sel=3;for(int i=0;i<Store.URLS.length;i++)if(Store.URLS[i].equals(Store.base(this)))sel=i;
    choose(c,"Provider",Store.NAMES,sel,new Pick(){public void at(int i){p().edit().putString("base",Store.URLS[i]).putString("key","").putString("model",i==0?"gemini-3.8-flash":"").apply();show(11);}});
    if(sel==3)field(c,"Server address","base",Store.base(this),InputType.TYPE_TEXT_VARIATION_URI);field(c,"API key","key",Store.key(this),InputType.TYPE_TEXT_VARIATION_PASSWORD);field(c,"Model","model",Store.model(this),InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);button(c,"Choose from my models",false,new Do(){public void go(){load();}});
    flag(c,"Fast answers","Tries Flash-Lite first","fast",true);flag(c,"Send my voice directly to Gemini","Best with the watch. Off sends text only.","direct",true);
    flag(c,"Private mode","Stops sending names, tasks, places and prayer times to the AI. Replying to people and ticking tasks by voice then work less well.","private",false);
  }
  private void listenPage(){
    LinearLayout c;
    c=card("Listening");choose(c,"Pause allowed while you speak",new String[]{"Short: 1 second, fastest reply","Normal: 1.5 seconds","Long: 3 seconds"},p().getInt("pause",1),new Pick(){public void at(int i){p().edit().putInt("pause",i).apply();}});
    final String[] lc={"en-US","en-PK","ur-PK"};choose(c,"Backup speech language",new String[]{"English (US)","English (Pakistan)","Urdu"},Arrays.asList(lc).indexOf(Store.lang(this)),new Pick(){public void at(int i){save("lang",lc[i]);}});
    field(c,"Home city, for weather","city",Store.city(this),InputType.TYPE_TEXT_FLAG_CAP_WORDS);flag(c,"Show long answers as notifications",null,"notify",true);
  }
  private void sosPage(){
    LinearLayout c;
    c=card("Emergency");text(c,"Say \u201cHelp, emergency\u201d to the watch. It texts your location to these numbers after a few seconds. Tap the watch again to cancel. It does not call the police or an ambulance.",13.5f,SOFT,false);
    field(c,"Up to 3 numbers, separated by commas","sos",p().getString("sos",""),InputType.TYPE_CLASS_TEXT);button(c,"Send a test SMS",false,new Do(){public void go(){String bad=Sos.problem(HomeActivity.this);if(bad!=null){toast(bad);return;}
      new AlertDialog.Builder(HomeActivity.this).setMessage("Send a test text with your location to "+android.text.TextUtils.join(", ",Sos.numbers(HomeActivity.this))+"?").setNegativeButton("Cancel",null).setPositiveButton("Send",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){toast("Finding your location…");Sos.send(getApplicationContext(),true);}}).show();}});
  }
  private void pcPage(){
    LinearLayout c;
    c=card("Your PC");text(c,"Run wrist_pc.py on the PC. It shows the address and key to enter here. Both must be on the same Wi-Fi. Then say \u201cshut down my PC\u201d to the watch.",13.5f,SOFT,false);field(c,"PC address","pcHost",p().getString("pcHost",""),InputType.TYPE_TEXT_VARIATION_URI);field(c,"Key","pcKey",p().getString("pcKey",""),InputType.TYPE_TEXT_VARIATION_PASSWORD);
    button(c,"Test connection",false,new Do(){public void go(){toast("Trying…");new Thread(){public void run(){String m;try{Pc.send(p().getString("pcHost",""),p().getString("pcKey",""),new JSONObject().put("do","ping"));m="Connected to your PC";}catch(Exception e){m=e.getMessage()!=null&&e.getMessage().startsWith("The PC")?e.getMessage():"Can't reach the PC. Check the address, the Wi-Fi and the firewall.";}final String s=m;runOnUiThread(new Runnable(){public void run(){toast(s);}});}}.start();}});
    button(c,"Shut down PC",false,new Do(){public void go(){pcPower("shutdown");}});button(c,"Cancel PC shutdown",false,new Do(){public void go(){pcPower("cancel");}});
  }
  private void projectsPage(){
    LinearLayout c;
    c=card("Vercel, Railway and GitHub");text(c,"Checks every "+Cloud.EVERY_MIN+" minutes. A crashed, failed or paused project beeps on the watch for one minute, and nothing stops it except a phone call. A payment email from Vercel or Railway gives a notification. GitHub: failed Actions runs, review requests, assignments and comments are spoken.",13.5f,SOFT,false);
    toggle(c,"Watch my projects",null,p().getBoolean("cloud",true),new Set(){public void to(boolean v){p().edit().putBoolean("cloud",v).apply();Cloud.plan(HomeActivity.this);}});
    field(c,"Vercel token",p().getString("vercelToken",""),InputType.TYPE_TEXT_VARIATION_PASSWORD,new Txt(){public void is(String s){save("vercelToken",s);Cloud.plan(HomeActivity.this);}});
    text(c,"vercel.com, Account Settings, Tokens, Create. Pick an expiry date.",12.5f,SOFT,false);
    field(c,"Railway account token",p().getString("railwayToken",""),InputType.TYPE_TEXT_VARIATION_PASSWORD,new Txt(){public void is(String s){save("railwayToken",s);Cloud.plan(HomeActivity.this);}});
    text(c,"railway.com, Account Settings, Tokens, Create. Leave the workspace empty for an account token.",12.5f,SOFT,false);
    field(c,"GitHub token",p().getString("githubToken",""),InputType.TYPE_TEXT_VARIATION_PASSWORD,new Txt(){public void is(String s){save("githubToken",s);Cloud.plan(HomeActivity.this);}});
    text(c,"github.com, Settings, Developer settings, Personal access tokens, Tokens (classic). Tick repo and notifications. Wrist AI only reads.",12.5f,SOFT,false);
    String cs=p().getString("cloudState","");long ca=p().getLong("cloudAt",0);if(ca>0){text(c,"Last check, "+Math.max(0,(System.currentTimeMillis()-ca)/60000)+" min ago",13,SOFT,false).setPadding(0,d(10),0,0);text(c,cs.isEmpty()?"Nothing to report":cs,14.5f,p().getInt("cloudBad",0)>0?PINK:INK,p().getInt("cloudBad",0)>0);}
    button(c,"Check now",true,new Do(){public void go(){toast("Checking\u2026");Cloud.check(HomeActivity.this,new Cloud.Done(){public void done(String s){if(isFinishing()||isDestroyed())return;toast(s.isEmpty()?"Checked":s);if(tab==15)show(15);}});}});
    button(c,"Test the alarm",false,new Do(){public void go(){new AlertDialog.Builder(HomeActivity.this).setTitle("Test the alarm").setMessage("It beeps for a full minute and cannot be stopped, the same as a real alert.").setNegativeButton("Cancel",null).setPositiveButton("Start",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){Hub.start(HomeActivity.this);Hub.siren(HomeActivity.this,"TJ, this was a test of the project alarm.");}}).show();}});
    text(c,"The tokens stay on this phone and only go to Vercel, Railway and GitHub. They can change your projects, so never share them. If one leaks, delete it on the website and make a new one.",12.5f,SOFT,false).setPadding(0,d(8),0,0);
  }
  private void appPage(){
    String vn=Updater.name(this);LinearLayout c=card("App");text(c,vn==null?"Wrist AI":"Wrist AI "+vn,15,INK,false);field(c,"Updates come from this GitHub repo","repo",Updater.repo(this),InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);button(c,"Check for updates",false,new Do(){public void go(){if(!Updater.repo(HomeActivity.this).isEmpty())toast("Checking\u2026");Updater.check(HomeActivity.this,true,fresh);}});
    c=card("Diagnostics");text(c,"Checks the phone, watch, AI link and PC. On the watch, say \u201cRun diagnostics\u201d.",13.5f,SOFT,false);button(c,"Run diagnostics",false,new Do(){public void go(){toast("Checking…");new Thread(){public void run(){final String s=Diag.run(HomeActivity.this);runOnUiThread(new Runnable(){public void run(){if(!isFinishing()&&!isDestroyed())new AlertDialog.Builder(HomeActivity.this).setTitle("Diagnostics").setMessage(s).setPositiveButton("OK",null).show();}});}}.start();}});
    c=card("Activity log");final String log=p().getString("log","Nothing yet");
    button(c,"Copy log",true,new Do(){public void go(){((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("log","Wrist AI "+Updater.name(HomeActivity.this)+", Android "+Build.VERSION.RELEASE+", "+Build.MANUFACTURER+" "+Build.MODEL+"\n"+log));toast("Copied");}});
    button(c,"Clear log",false,new Do(){public void go(){p().edit().remove("log").commit();show(18);}});TextView t=text(c,log,11.5f,SOFT,false);t.setTypeface(Typeface.MONOSPACE);t.setPadding(0,d(10),0,0);
  }
  private void alertsPage(){
    LinearLayout c;
    c=card(null);toggle(c,"Speak alerts","Keeps a small notification so Android lets me speak in the background",p().getBoolean("hub",true),new Set(){public void to(boolean v){p().edit().putBoolean("hub",v).apply();if(v)Hub.start(HomeActivity.this);else stopService(new Intent(HomeActivity.this,Hub.class));}});
    c=card("Calls and messages");flag(c,"Incoming calls","\u201cTJ, Ali is calling\u201d","say_calls",true);flag(c,"WhatsApp",null,"say_whatsapp",true);flag(c,"SMS",null,"say_sms",true);flag(c,"Email",null,"say_mail",true);flag(c,"Other chat apps","Telegram, Messenger, Instagram and more","say_chat",true);flag(c,"Lower the ringtone while a call is announced","It goes back up after the call","softRing",true);
    c=card("Prayer times");toggle(c,"Tell me when each prayer starts","A soft bell, then \u201cTJ, it's time for Asr\u201d",p().getBoolean("azan",true),new Set(){public void to(boolean v){p().edit().putBoolean("azan",v).apply();Prayer.schedule(HomeActivity.this);}});
    button(c,"Times and settings",false,new Do(){public void go(){show(1);}});
    c=card("Weather and phone");toggle(c,"Temperature changes","Outside air where you are, 7 AM to 11 PM",p().getBoolean("temp",true),new Set(){public void to(boolean v){p().edit().putBoolean("temp",v).apply();if(v)Hub.weather(HomeActivity.this);else Hub.planWeather(HomeActivity.this);}});
    final int[] st={2,3,5};int si=p().getInt("tempStep",3);choose(c,"Speak when it changes by",new String[]{"2 degrees","3 degrees","5 degrees"},si==2?0:si==5?2:1,new Pick(){public void at(int i){p().edit().putInt("tempStep",st[i]).apply();}});
    flag(c,"Rain in the next 2 hours",null,"say_rain",true);flag(c,"Phone battery at 20% and 10%",null,"say_battery",true);flag(c,"Charging done or unplugged early","Fully charged (not at night), or the charger came out at 30% or less","say_charge",true);
    c=card("Rides, quiet and volume");flag(c,"Ride and delivery alerts","inDrive, Careem, Uber, Bykea, Yango, foodpanda: arrived, on the way, cancelled","say_ride",true);flag(c,"Quiet when the phone is on Do Not Disturb","Calls and ride alerts still speak","dndSync",true);flag(c,"Louder in noisy places","Uses the background noise the watch hears when you talk","noiseVol",true);
    c=card("Reading messages");flag(c,"Read the message too","People near you can hear it","readText",false);boolean hasHome=Mind.place(Store.places(this),"home")!=null;
    toggle(c,"Only at home",hasHome?"Turns on when you reach Home and off when you leave. You can still switch it yourself.":"Save a place called Home first, on the Places tab.",p().getBoolean("readAuto",true),new Set(){public void to(boolean v){p().edit().putBoolean("readAuto",v).apply();}});
    c=card("Where alerts play");final String[] w={"watch","phone","both"};int now=Arrays.asList(w).indexOf(p().getString("where","watch"));choose(c,"Calls, messages, places and weather",new String[]{"Watch only, phone stays silent","Phone only","Watch and phone"},now,new Pick(){public void at(int i){save("where",w[i]);}});
    text(c,"If the watch is not connected, you still get a notification. Prayer times have their own phone switch.",13,SOFT,false);
    c=card("Try it");button(c,"Test a temperature alert",false,new Do(){public void go(){Hub.say(HomeActivity.this,Lines.temp(18,14,Store.urdu(HomeActivity.this)),Hub.TEST);}});
    button(c,"Test a message alert",false,new Do(){public void go(){Hub.say(HomeActivity.this,Lines.message("Ali","","WhatsApp","whatsapp","",Store.urdu(HomeActivity.this)),Hub.TEST);}});
  }
  private void load(){
    toast("Loading…");final String u=Store.base(this),k=Store.key(this);new Thread(){public void run(){List<String> m=null;String e=null;try{m=new Brain(u,k,"",false).models();}catch(Exception x){e=x instanceof java.net.UnknownHostException?"Can't reach that server.":x.getMessage();}
      final List<String> ms=m;final String er=e;runOnUiThread(new Runnable(){public void run(){if(isFinishing()||isDestroyed())return;if(ms==null||ms.isEmpty()){toast(er==null?"No models found":er);return;}
        final String[] a=ms.toArray(new String[0]);new AlertDialog.Builder(HomeActivity.this).setTitle("Pick a model").setItems(a,new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int i){save("model",a[i]);show(11);}}).show();}});}}.start();
  }
}
