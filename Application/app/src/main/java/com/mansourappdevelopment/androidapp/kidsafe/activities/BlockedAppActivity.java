package com.mansourappdevelopment.androidapp.kidsafe.activities;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.mansourappdevelopment.androidapp.kidsafe.R;

import static com.mansourappdevelopment.androidapp.kidsafe.services.MainForegroundService.BLOCKED_APP_NAME_EXTRA;

public class BlockedAppActivity extends AppCompatActivity {
	public static final String BLOCK_REASON_EXTRA = "com.mansourappdevelopment.androidapp.kidsafe.activities.BLOCK_REASON_EXTRA";
	private TextView txtBlockedAppName;
	private TextView txtBlockedReason;
	
	@Override
	protected void onCreate(Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
		setContentView(R.layout.activity_blocked_app);
		
		txtBlockedAppName = findViewById(R.id.txtBlockedAppName);
		txtBlockedReason = findViewById(R.id.txtBlockedReason);
		Intent intent = getIntent();
		String blockedAppName = intent.getStringExtra(BLOCKED_APP_NAME_EXTRA);
		String blockedReason = intent.getStringExtra(BLOCK_REASON_EXTRA);
		txtBlockedAppName.setText(blockedAppName);
		if (blockedReason != null && !blockedReason.isEmpty()) {
			txtBlockedReason.setText(blockedReason);
		}
	}
	
	@Override
	public void onBackPressed() {
		Intent intent = new Intent(Intent.ACTION_MAIN);
		intent.addCategory(Intent.CATEGORY_HOME);
		intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
		startActivity(intent);
	}
}
