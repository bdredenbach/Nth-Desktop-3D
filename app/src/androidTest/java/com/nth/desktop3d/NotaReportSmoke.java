package com.nth.desktop3d;

import android.app.AlertDialog;
import android.app.Instrumentation;
import android.view.View;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import java.io.IOException;
import java.util.List;
import org.json.JSONObject;

/** The dialog runs normally while its network transport stays inside the fixture. */
final class NotaReportSmoke extends Trial093Support {
    private AlertDialog dialog;
    NotaReportSmoke(Instrumentation test, MainActivity activity, String output){super(test, activity, output);}

    void run() {
        // Enter from a real completed reply and dismiss before authorizing a send.
        main(()->{
            call(activity,"closePanel");
            model.set("cloud_ai",0);
            call(activity,"showSettings","nota");
            NotaChatView chat=(NotaChatView)field(field(activity,"settingsStudio"),"chat");
            chat.newChat();
            chat.begin("Private test question");
            chat.finish(LiveAnswer.plain("Synthetic answer","AI answer"),true);
            View report=find(v->"Report this Nth Nota AI reply".contentEquals(String.valueOf(v.getContentDescription())));
            check(report!=null && report.performClick(),"A completed reply has no working report action");
        });
        systemClick("Cancel");
        List<JSONObject> requests=new java.util.concurrent.CopyOnWriteArrayList<>();
        LiveQuestions.Transport transport=new LiveQuestions.Transport(){
            public String get(String url){throw new AssertionError("Unexpected report GET");}
            public String post(String url,String body) throws Exception{
                check(LiveQuestions.REPORT.equals(url),"Report used a different endpoint");
                JSONObject payload=new JSONObject(body);
                requests.add(payload);
                if(requests.size()==1)throw new IOException("Provider HTTP 429");
                if(requests.size()==2)return "{\"ok\":true,\"id\":\"another-report\"}";
                return new JSONObject().put("ok",true).put("id",payload.getString("id")).toString();
            }
        };
        try{
            main(()->{
                dialog=NotaReportDialog.show(activity,"Synthetic answer to redact",transport);
                check(requests.isEmpty(),"Showing a report sent data");
                View root=dialog.getWindow().getDecorView();
                EditText excerpt=(EditText)find(root,v->"Reply excerpt".contentEquals(String.valueOf(v.getContentDescription())));
                EditText details=(EditText)find(root,v->"Details (optional)".contentEquals(String.valueOf(v.getContentDescription())));
                Spinner reason=(Spinner)find(root,v->v instanceof Spinner);
                excerpt.setText("Reviewed excerpt");
                details.setText("Synthetic feedback");
                reason.setSelection(1);
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            });
            await(()->message("The reporting limit was reached."),"A rate limit looked like a received report");
            main(()->dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick());
            await(()->message("Delivery could not be confirmed."),"A mismatched acknowledgement was accepted");
            main(()->dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick());
            await(()->message("Your report was received."),"Receipt was never confirmed");
            check(requests.size()==3,"Unexpected automatic report submission");
            JSONObject report=requests.get(0);
            check(report.length()==5 && report.optBoolean("consentAccepted")
                    && report.optString("reason").equals("Misleading or incorrect")
                    && report.optString("text").equals("Reviewed excerpt")
                    && report.optString("details").equals("Synthetic feedback")
                    && !report.optString("id").isEmpty(),"Included data differed from the consented fields");
            for(JSONObject retry:requests)check(retry.toString().equals(report.toString()),"Retry changed the report or its identity");
        }finally{main(()->{if(dialog!=null)dialog.dismiss();});}
    }
    private boolean message(String prefix) {
        return find(dialog.getWindow().getDecorView(),v->v instanceof TextView
                && ((TextView)v).getText().toString().startsWith(prefix))!=null;
    }
}
