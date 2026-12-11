package com.nth.desktop3d;

import android.app.Activity;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.*;
import android.view.View;
import android.view.WindowManager;
import com.google.android.libraries.launcherclient.ILauncherOverlay;
import com.google.android.libraries.launcherclient.ILauncherOverlayCallback;
import java.util.ArrayDeque;

/** Version-negotiated Google overlay, bounded startup, and a local connection report. */
final class DiscoverClient {
    static final String GOOGLE="com.google.android.googlequicksearchbox";
    private static final long STARTUP_MS=15000, DISPLAY_MS=8000;
    private final Activity activity;private final View desktop;private final Runnable unavailable,attention;private Runnable desktopReturn=()->{};
    private final Handler main=new Handler(Looper.getMainLooper());private final ArrayDeque<String> events=new ArrayDeque<>();
    private ILauncherOverlay overlay;private ServiceConnection connection;private ILauncherOverlayCallback activeCallback;
    private boolean bound,ready,usable,requested,resumed,started,destroyed,showing,opening,allowScroll,attached,failed,reporting;
    private int generation,attempt,attachment,apiVersion=1,serviceStatus=-1,recoveryStep;private String status="Not connected",result="NOT_TRIED",targetOverride,componentOverride,serviceName="Not resolved",servicePermission="None",googleVersion="Not checked";
    private String bindingSession=java.util.UUID.randomUUID().toString();
    private long began;private Runnable deadline,recovery;private boolean legacyAttach,cleanNextBind,rebound;private String windowContract="Not submitted",binderInterface="Not received";
    DiscoverClient(Activity activity,View desktop,Runnable unavailable,Runnable attention){this.activity=activity;this.desktop=desktop;this.unavailable=unavailable;this.attention=attention;}
    private long versionCode(PackageInfo info){return Build.VERSION.SDK_INT>=28?info.getLongVersionCode():info.versionCode;}
    void onDesktopReturn(Runnable restore){desktopReturn=restore;}
    private void returned(){main.post(()->{if(!destroyed)desktopReturn.run();});}
    String status(){return status;}
    boolean showing(){return showing;}
    boolean isConnecting(){return requested&&!showing&&!usable;}
    boolean needsAttention(){return !showing&&(result.equals("OPEN_UNCONFIRMED")||result.equals("PAUSED"));}
    boolean canKeepOpen(){return overlay!=null&&attached&&!failed;}
    private String target(){return targetOverride==null?GOOGLE:targetOverride;}
    private Intent intent(){Intent value=new Intent("com.android.launcher3.WINDOW_OVERLAY").setPackage(target()).setData(new Uri.Builder().scheme("app").encodedAuthority(activity.getPackageName()+":"+android.os.Process.myUid()).appendQueryParameter("v","7").appendQueryParameter("cv","9").appendQueryParameter("client_session",bindingSession).build());if(componentOverride!=null)value.setClassName(target(),componentOverride);return value;}
    private void event(String text){long elapsed=began==0?0:SystemClock.elapsedRealtime()-began;events.addLast(elapsed+" ms · "+text);while(events.size()>40)events.removeFirst();}
    private void persist(){if(events.isEmpty())return;activity.getSharedPreferences("discover_connection",0).edit().putString("last_report",report()).apply();}
    String report(){
        String version="unknown";try{PackageInfo info=activity.getPackageManager().getPackageInfo(activity.getPackageName(),0);version=info.versionName+" ("+versionCode(info)+")";}catch(PackageManager.NameNotFoundException ignored){}
        boolean debug=(activity.getApplicationInfo().flags&ApplicationInfo.FLAG_DEBUGGABLE)!=0;
        String text="Nth Desktop 3D · Google Discover connection\nLauncher: "+version+"\nBuild: "+(debug?"Google-enabled (app debugging enabled)":"Standard release")+"\nAndroid: "+Build.VERSION.RELEASE+" (API "+Build.VERSION.SDK_INT+")\nDevice: "+Build.MANUFACTURER+" "+Build.MODEL+"\nGoogle app: "+googleVersion+"\nProvider: "+target()+"\nService: "+serviceName+"\nService permission: "+servicePermission+"\nBinder interface: "+binderInterface+"\nOverlay API: "+apiVersion+"; client v7/cv9\nOutcome: "+result+"\nStatus: "+status+"\nReady bits: "+serviceStatus+"\nStarted: "+started+", resumed: "+resumed+", attach sent: "+attached+", visible: "+showing+"\nWindow: "+windowContract+"\nStartup allowance: 15 seconds; display allowance: 8 seconds\n\nConnection events\n"+String.join("\n",events);
        if(events.isEmpty()){String last=activity.getSharedPreferences("discover_connection",0).getString("last_report","");if(!last.isEmpty())text+="\n\nPrevious attempt\n"+last;}
        return text;
    }
    void start(){started=true;state();}
    void resume(){resumed=true;state();if(ready&&requested)openReady();}
    void pause(){resumed=false;close();state();persist();}
    void stop(){started=false;close();state();}
    private void state(){if(overlay==null||!attached)return;int flags=(started?1:0)|(resumed?2:0);remote("Activity lifecycle",()->{if(apiVersion>=4)overlay.setActivityState(flags);else if(resumed)overlay.onResume();else overlay.onPause();});}
    private void freshBinding(){
        disconnect();
        bindingSession=java.util.UUID.randomUUID().toString();
        cleanNextBind=true;
    }
    void reconnect(){
        persist();
        freshBinding();
        events.clear();
        requested=opening=failed=false;
        activity.getSharedPreferences("discover_connection",0).edit().putBoolean("clean_attach",true).apply();
        result="NOT_TRIED";
        status="Ready to retry";
    }
    void providerChanged(){
        boolean reopen=requested||showing;
        reconnect();
        if(reopen&&resumed)open();
    }
    void configurationChanged(){close();if(overlay!=null){quiet(()->overlay.windowDetached(true));attached=false;attach(generation);}}
    void open(){
        if(destroyed)return;
        if(requested||showing)return;
        if(failed||(bound&&overlay==null))freshBinding();
        requested=true;opening=false;allowScroll=false;failed=false;reporting=false;rebound=false;if(!bound)legacyAttach=false;recoveryStep=0;began=SystemClock.elapsedRealtime();events.clear();attempt++;result="CONNECTING";event("User requested Google Discover");
        if(!bound&&!connect())return;
        if(usable&&overlay!=null){openReady();return;}
        status="Connecting to Google Discover Allowing up to 15 seconds for startup.";schedule(STARTUP_MS,false);scheduleRecovery();
    }
    private boolean connect(){
        final int token=++generation;apiVersion=1;serviceStatus=-1;attached=false;ready=usable=false;serviceName="Not resolved";servicePermission="None";windowContract="Not submitted";binderInterface="Not received";
        android.content.SharedPreferences history=activity.getSharedPreferences("discover_connection",0);
        try{PackageInfo launcher=activity.getPackageManager().getPackageInfo(activity.getPackageName(),0);long last=history.getLong("launcher_update",-1);cleanNextBind|=history.getBoolean("clean_attach",false)||(last>=0&&last!=launcher.lastUpdateTime)||(last<0&&launcher.lastUpdateTime>launcher.firstInstallTime);}catch(PackageManager.NameNotFoundException ignored){}
        PackageManager pm=activity.getPackageManager();
        try{PackageInfo info=pm.getPackageInfo(target(),0);googleVersion=info.versionName+" ("+versionCode(info)+")";long previous=history.getLong("provider_update_"+target(),-1);cleanNextBind|=previous>=0&&previous!=info.lastUpdateTime;if(!info.applicationInfo.enabled){fail("APP_DISABLED","The Google app is disabled. Enable it in App info, then retry.");return false;}}
        catch(PackageManager.NameNotFoundException absent){googleVersion="Not installed";fail("APP_MISSING","The Google app is not installed or is unavailable in this Android profile.");return false;}
        final Intent bindIntent=intent();
        try{
            ResolveInfo match=pm.resolveService(bindIntent,PackageManager.GET_META_DATA);
            if(match==null||match.serviceInfo==null){fail("SERVICE_UNAVAILABLE","This Google app version exposes no compatible overlay service to Nth Desktop.");return false;}
            ServiceInfo service=match.serviceInfo;serviceName=service.packageName+"/"+service.name;servicePermission=service.permission==null?"None":service.permission;apiVersion=Math.max(1,service.metaData==null?1:service.metaData.getInt("service.api.version",1));event("Resolved overlay API "+apiVersion+" · "+serviceName);
            if(!service.enabled||!service.exported){fail("SERVICE_DISABLED","Google's overlay service is disabled or is not exported to other apps.");return false;}
            if(service.permission!=null&&pm.checkPermission(service.permission,activity.getPackageName())!=PackageManager.PERMISSION_GRANTED){event("Required permission denied: "+service.permission);fail("PERMISSION_DENIED","Android requires a Google overlay permission this installation does not have. The connection report identifies it.");return false;}
            bindIntent.setComponent(new ComponentName(service.packageName,service.name));
        }catch(SecurityException denied){event(denied.getClass().getSimpleName()+": "+safe(denied));fail("PERMISSION_DENIED","Android denied access while checking Google's overlay service.");return false;}
        connection=new ServiceConnection(){
            @Override public void onServiceConnected(ComponentName name,IBinder binder){
                if(destroyed||token!=generation)return;
                try{
                    if(!name.equals(bindIntent.getComponent())){fail("UNEXPECTED_SERVICE","Android returned a different overlay service than the one resolved for Google Discover.");return;}
                    String descriptor=binder.getInterfaceDescriptor();
                    boolean unadvertised=descriptor==null||descriptor.isEmpty();
                    binderInterface=unadvertised?"Not advertised (empty)":descriptor;
                    event("Service connected · interface "+binderInterface);
                    if(!unadvertised&&!"com.google.android.libraries.launcherclient.ILauncherOverlay".equals(descriptor)){fail("PROTOCOL_MISMATCH","The service returned an unsupported overlay interface: "+descriptor);return;}
                    // Some Google builds forward Binder transactions without advertising
                    // a descriptor. An empty descriptor is not an incompatible protocol.
                    // Submit the known contract and require the usual remote callbacks;
                    // neither binding nor a successful oneway call marks the feed ready.
                    if(unadvertised)event("Interface name unavailable; checking the overlay through window and readiness callbacks");
                    overlay=ILauncherOverlay.Stub.asInterface(binder);desktop.post(()->attach(token));
                }catch(RemoteException|RuntimeException error){remoteFailure("Service connection",error);}
            }
            @Override public void onServiceDisconnected(ComponentName name){bindingInterrupted(token,"SERVICE_DISCONNECTED","Google's overlay service disconnected.");}
            @Override public void onNullBinding(ComponentName name){lost(token,"NULL_BINDING","Google returned no overlay connection. Its access rules may reject this launcher build.");}
            @Override public void onBindingDied(ComponentName name){
                bindingInterrupted(token,"BINDING_DIED","The Google connection expired. Retry to reconnect.");
            }
        };
        try{bound=activity.bindService(bindIntent,connection,Context.BIND_AUTO_CREATE|Context.BIND_IMPORTANT|Context.BIND_ADJUST_WITH_ACTIVITY);event("bindService returned "+bound);if(!bound){fail("BIND_REJECTED","Android could not bind Google's overlay service.");return false;}return true;}
        catch(SecurityException denied){bound=false;event(denied.getClass().getSimpleName()+": "+safe(denied));fail("PERMISSION_DENIED","Google or Android rejected this launcher’s access to the overlay service.");return false;}
        catch(RuntimeException error){bound=false;remoteFailure("Bind",error);return false;}
    }
    private void bindingInterrupted(int token,String code,String message){
        if(destroyed||token!=generation)return;
        if(!resumed||(!requested&&!showing)||rebound){
            lost(token,code,message);
            return;
        }
        // A dead connection may retain its binding identity. Give a foreground
        // swipe one new session, even if the provider exited while visible.
        if(showing)began=SystemClock.elapsedRealtime();
        rebound=true;
        freshBinding();
        requested=true;
        opening=false;
        recoveryStep=0;
        result="CONNECTING";
        status="Reconnecting to Google Discover";
        event(code+" · opening a fresh binding session");
        returned();
        int session=generation;
        main.postDelayed(()->{
            if(destroyed||!resumed||!requested||session!=generation)return;
            long remaining=STARTUP_MS-(SystemClock.elapsedRealtime()-began);
            if(remaining<=0){fail(code,message);return;}
            if(connect()){schedule(remaining,false);scheduleRecovery();}
        },500);
    }
    private void visible(String reason){
        showing=true;requested=false;opening=false;ready=usable=true;allowScroll=true;cancelDeadline();cancelRecovery();result="VISIBLE";status="Google Discover overlay is visible";event(reason);persist();
        try{android.content.SharedPreferences.Editor history=activity.getSharedPreferences("discover_connection",0).edit();history.putLong("launcher_update",activity.getPackageManager().getPackageInfo(activity.getPackageName(),0).lastUpdateTime).putLong("provider_update_"+target(),activity.getPackageManager().getPackageInfo(target(),0).lastUpdateTime).putBoolean("clean_attach",false).apply();}catch(PackageManager.NameNotFoundException ignored){}
    }
    private ILauncherOverlayCallback callback(int token,int attachToken){return new ILauncherOverlayCallback.Stub(){
        public void overlayScrollChanged(float progress){main.post(()->{
            if(destroyed||token!=generation||attachToken!=attachment||failed||!resumed||(!requested&&!allowScroll&&!showing))return;
            float p=Float.isFinite(progress)?Math.max(0,Math.min(1,progress)):0;boolean before=showing;
            if(p>.01f){desktop.setTranslationX(desktop.getWidth()*p);if(!before)visible("Google reported visible content; startup recovery stopped");}
            else if(before){showing=false;requested=false;opening=false;allowScroll=false;cancelDeadline();cancelRecovery();desktop.setTranslationX(0);result=ready?"READY":"IDLE";status="Google Discover overlay closed";event("Google overlay closed");persist();returned();}
        });}
        public void overlayStatusChanged(int value){main.post(()->{
            if(destroyed||token!=generation||attachToken!=attachment||overlay==null||failed)return;
            cancelRecovery();serviceStatus=value;ready=(value&1)!=0;if(ready)usable=true;event("Google status bits: "+value);
            if(!requested&&result.equals("CANCELED")){persist();return;}
            // Readiness may temporarily clear while a visible feed refreshes.
            // Its scroll/close callback, rather than status bits, owns visibility.
            if(showing){cancelDeadline();status="Google Discover overlay is visible";result="VISIBLE";}
            else if(ready){usable=true;status="Google Discover connected";if(requested)openReady();else if(!needsAttention())result="READY";}
            else status="Google connected, but has not marked feed content ready.";
            persist();
        });}
    };}
    private void attach(int token){
        if(destroyed||token!=generation||overlay==null||failed)return;
        if(!desktop.isAttachedToWindow()){main.postDelayed(()->attach(token),100);return;}
        WindowManager.LayoutParams params=new WindowManager.LayoutParams();params.copyFrom(activity.getWindow().getAttributes());
        // Google expects the activity token carried by these attributes. The view's
        // window token identifies a subwindow parent and cannot replace it.
        if(params.token==null){windowContract="Activity token missing";fail("WINDOW_TOKEN_MISSING","Android has not supplied the launcher's activity window token. Return to the desktop, then retry.");return;}
        windowContract="Activity attributes; type "+params.type+"; distinct from view token: "+!params.token.equals(desktop.getWindowToken());
        event("Window contract · "+windowContract);
        if(cleanNextBind){
            event("Update or repair: clearing the previous Google window registration");
            if(!remote("Reset overlay registration",()->{overlay.closeOverlay(0);if(apiVersion>=4)overlay.setActivityState(0);else overlay.onPause();overlay.windowDetached(false);}))return;
            cleanNextBind=false;
        }
        activeCallback=callback(token,++attachment);
        if(!remote("Attach window",()->{if(apiVersion<3||legacyAttach)overlay.windowAttached(params,activeCallback,15);else{Bundle bundle=new Bundle();bundle.putParcelable("layout_params",params);bundle.putParcelable("configuration",activity.getResources().getConfiguration());bundle.putInt("client_options",15);bundle.putInt("system_ui_visibility",desktop.getSystemUiVisibility());overlay.windowAttached2(bundle,activeCallback);}}))return;
        attached=true;if(needsAttention())allowScroll=true;event("Submitted activity window attributes · "+(apiVersion<3||legacyAttach?"legacy":"bundle"));state();persist();
    }
    // A stale service or window registration can silently accept oneway calls.
    // Recover only a missing callback, never an explicit content/permission error.
    // Both recovery stages share the original 15-second startup deadline.
    // Intent extras do not change Android's cached binding identity. A new URI
    // session on the final recovery requests a fresh onBind while preserving the
    // required launcher package/UID authority and protocol versions. Never retry
    // an explicit status, a visible feed, a canceled attempt or a manual pause.
    private void scheduleRecovery(){
        cancelRecovery();int request=attempt;
        recovery=()->{
            recovery=null;if(destroyed||request!=attempt||!requested||failed||serviceStatus>=0||ready)return;
            if(recoveryStep++==0){
                event("No readiness callback; refreshing window registration");
                if(overlay!=null&&attached){quiet(()->overlay.windowDetached(false));attached=false;attach(generation);}
                scheduleRecovery();
            }else{
                event("Still no readiness callback; reconnecting with legacy window attachment");
                long remaining=STARTUP_MS-(SystemClock.elapsedRealtime()-began);freshBinding();legacyAttach=true;event("Created a fresh binding session to discard a cached silent connection");
                if(remaining>0&&connect())schedule(remaining,false);
            }
            persist();
        };main.postDelayed(recovery,4000);
    }
    private void cancelRecovery(){if(recovery!=null)main.removeCallbacks(recovery);recovery=null;}
    private void openReady(){
        if(opening||showing||overlay==null||!attached||!resumed||failed)return;
        opening=true;allowScroll=true;cancelRecovery();status="Google connected. Opening the feed";event("Sent completed feed swipe and openOverlay");
        if(remote("Open overlay",()->{overlay.startScroll();overlay.onScroll(1f);overlay.endScroll();overlay.openOverlay(new CrystalPreferences(activity).feed3dTransition()?1:0);}))schedule(DISPLAY_MS,true);
    }
    void pauseRetries(){
        if(failed||showing)return;requested=false;opening=false;allowScroll=attached;cancelDeadline();cancelRecovery();result="PAUSED";status="Automatic retries paused. The Google connection is kept; Retry remains available.";event("User paused automatic retries without disconnecting");persist();attention.run();
    }
    void keepOpen(){if(overlay==null||!attached||!resumed||failed)return;desktop.setTranslationX(desktop.getWidth());visible("User kept the connected Google feed open");}

    private void schedule(long delay,boolean display){cancelDeadline();int token=generation,request=attempt;deadline=()->{if(destroyed||token!=generation||request!=attempt||!requested||showing||failed)return;if(display){requested=false;opening=false;result="OPEN_UNCONFIRMED";status="Google is connected. Automatic retries are paused because display confirmation is missing. Keep the feed open or retry when needed.";event("Display confirmation missing; kept connection and paused automatic recovery");persist();attention.run();}else if(overlay==null)fail("SERVICE_TIMEOUT","Android accepted the bind request but Google did not return a service within 15 seconds.");else if(serviceStatus<0)fail("NO_STATUS","Google connected but sent no readiness response within 15 seconds, including after a fresh connection. Open the Google app, then retry; its feed service may be stalled.");else fail("CONTENT_NOT_READY","Google connected but reported that feed content was not ready after 15 seconds. Check Discover in the Google app, then retry.");};main.postDelayed(deadline,delay);}
    private void cancelDeadline(){if(deadline!=null)main.removeCallbacks(deadline);deadline=null;}
    boolean close(){boolean was=showing||requested||opening||needsAttention();boolean canceled=requested&&!failed;boolean wasVisible=showing;requested=false;opening=false;allowScroll=false;cancelDeadline();cancelRecovery();if(overlay!=null)quiet(()->overlay.closeOverlay(0));showing=false;desktop.setTranslationX(0);if(canceled){result="CANCELED";status="Google Discover connection canceled";event("User left or canceled the pending connection");persist();}else if(!failed&&(wasVisible||needsAttention())){result=ready?"READY":"IDLE";status=ready?"Google Discover connected":"Google Discover closed";event("User closed the feed");persist();}if(was)returned();return was;}
    private void lost(int token,String code,String message){
        if(destroyed||token!=generation)return;
        boolean active=requested||showing;
        freshBinding();
        if(active){
            requested=true;
            fail(code,message);
        }else{
            if(!result.equals("CANCELED")){result=code;status=message;}
            event(code);
            persist();
            returned();
        }
    }
    private void fail(String code,String message){boolean notify=requested&&!destroyed;failed=true;requested=false;opening=false;allowScroll=false;ready=false;cancelDeadline();cancelRecovery();result=code;status=message;event(code+" · "+message);if(overlay!=null)quiet(()->overlay.closeOverlay(0));showing=false;desktop.setTranslationX(0);returned();persist();if(notify&&!reporting){reporting=true;main.post(()->{reporting=false;if(!destroyed&&failed)unavailable.run();});}}
    private interface Remote {void run()throws RemoteException;}
    private boolean remote(String stage,Remote work){try{work.run();return true;}catch(RemoteException|RuntimeException error){remoteFailure(stage,error);return false;}}
    private void quiet(Remote work){try{work.run();}catch(RemoteException|RuntimeException ignored){}}
    private void remoteFailure(String stage,Exception error){event(stage+" · "+error.getClass().getSimpleName()+": "+safe(error));fail(error instanceof SecurityException?"PERMISSION_DENIED":"REMOTE_ERROR",stage+" failed. The connection report contains the error type and details.");}
    private String safe(Exception error){String message=error.getMessage();if(message==null)return "No further message";return message.replace('\n',' ').replace('\r',' ').substring(0,Math.min(300,message.length()));}
    private void disconnect(){cancelDeadline();cancelRecovery();allowScroll=false;++generation;++attachment;if(overlay!=null)quiet(()->{overlay.closeOverlay(0);if(apiVersion>=4)overlay.setActivityState(0);else overlay.onPause();overlay.windowDetached(activity.isChangingConfigurations());});overlay=null;activeCallback=null;attached=false;ready=usable=false;showing=false;desktop.setTranslationX(0);if(bound&&connection!=null)try{activity.unbindService(connection);}catch(IllegalArgumentException ignored){}connection=null;bound=false;}
    void disable(){requested=false;opening=false;disconnect();}
    void destroy(){destroyed=true;main.removeCallbacksAndMessages(null);disconnect();}
}
