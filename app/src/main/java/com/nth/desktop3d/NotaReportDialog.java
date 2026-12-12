package com.nth.desktop3d;

import android.app.AlertDialog;
import android.content.Context;
import android.text.InputFilter;
import android.view.View;
import android.widget.*;
import java.io.IOException;
import java.util.UUID;
import org.json.JSONObject;

final class NotaReportDialog {
    private static final String[] REASONS = {"Unsafe or offensive", "Misleading or incorrect",
            "Outside the app’s purpose", "Other"};

    static AlertDialog show(Context context, String answer, LiveQuestions.Transport transport) {
        LinearLayout body = Ui.column(context);
        int pad = Ui.dp(context, 18);
        body.setPadding(pad, pad, pad, 0);
        body.setFocusableInTouchMode(true);
        body.addView(Ui.text(context, "An Nth Experience receives the reason, reply excerpt and optional details you review below. Remove any personal information. Sending a report uses the internet, including when cloud questions are off.", 14, Ui.TEXT));
        body.addView(Ui.text(context, "Reason", 14, Ui.TEXT));
        Spinner reason = new Spinner(context);
        reason.setContentDescription("Report reason");
        ArrayAdapter<String> choices = new ArrayAdapter<>(context, android.R.layout.simple_spinner_item, REASONS);
        choices.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        reason.setAdapter(choices);
        body.addView(reason);
        EditText excerpt = field(context, body, "Reply excerpt", 8000, 4);
        excerpt.setText(answer);
        EditText details = field(context, body, "Details (optional)", 2000, 2);
        TextView status = Ui.text(context, "", 14, Ui.TEXT);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        body.addView(status);
        ScrollView scroll = new ScrollView(context);
        scroll.addView(body);
        AlertDialog dialog = new AlertDialog.Builder(context).setTitle("Report this reply")
                .setView(scroll).setNegativeButton("Cancel", null).setPositiveButton("Send report", null).create();
        Ui.themeDialog(dialog);
        dialog.setOnDismissListener(ignored -> transport.cancel());
        Button send = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        // An uncertain acknowledgement can be retried with the same ID. Editing creates a new report.
        send.setOnClickListener(new View.OnClickListener() {
            String previousPayload, id;
            @Override public void onClick(View v) {
                String text = excerpt.getText().toString().trim();
                if (text.isEmpty()) { excerpt.setError("Include an excerpt of the reply."); return; }
                try {
                    JSONObject report = new JSONObject().put("reason", reason.getSelectedItem().toString())
                            .put("text", text).put("details", details.getText().toString()).put("consentAccepted", true);
                    String payload = report.toString();
                    if (!payload.equals(previousPayload)) id = UUID.randomUUID().toString();
                    previousPayload = payload;
                    String request = report.put("id", id).toString();
                    String sentId = id;
                    send.setEnabled(false);
                    reason.setEnabled(false);
                    excerpt.setEnabled(false);
                    details.setEnabled(false);
                    status.setText("Sending report…");
                    new Thread(() -> {
                        String result;
                        boolean received;
                        try {
                            JSONObject ack = new JSONObject(transport.post(LiveQuestions.REPORT, request));
                            if (!ack.optBoolean("ok") || !sentId.equals(ack.optString("id"))) throw new IOException();
                            received = true;
                            result = "Your report was received.";
                        } catch (Exception error) {
                            received = false;
                            result = "Provider HTTP 429".equals(error.getMessage())
                                    ? "The reporting limit was reached. Please try again later."
                                    : "Delivery could not be confirmed. Check your connection and try again.";
                        }
                        final boolean complete = received;
                        final String message = result;
                        status.post(() -> {
                            if (!dialog.isShowing()) return;
                            status.setText(message);
                            if (complete) {
                                send.setVisibility(View.GONE);
                                dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setText("Done");
                            } else {
                                send.setText("Retry");
                                send.setEnabled(true);
                                reason.setEnabled(true);
                                excerpt.setEnabled(true);
                                details.setEnabled(true);
                            }
                        });
                    }, "NthReport").start();
                } catch (org.json.JSONException invalid) {
                    status.setText("Could not prepare the report. Review the fields and try again.");
                }
            }
        });
        return dialog;
    }

    private static EditText field(Context context, LinearLayout body, String label, int limit, int lines) {
        body.addView(Ui.text(context, label, 14, Ui.TEXT));
        EditText field = new EditText(context);
        field.setContentDescription(label);
        field.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        field.setMaxLines(lines);
        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(limit)});
        body.addView(field);
        return field;
    }
}
