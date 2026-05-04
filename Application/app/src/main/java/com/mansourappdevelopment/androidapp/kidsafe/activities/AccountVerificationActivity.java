package com.mansourappdevelopment.androidapp.kidsafe.activities;

import android.content.Intent;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.mansourappdevelopment.androidapp.kidsafe.R;
import com.mansourappdevelopment.androidapp.kidsafe.utils.LocaleUtils;

public class AccountVerificationActivity extends AppCompatActivity {
	private static final String TAG = "AccountVerification";
	private Button btnVerify;
	private CountDownTimer resendTimer;
	
	@Override
	protected void onCreate(Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
		setContentView(R.layout.activity_account_verification);

		FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
		if (user == null) {
			startActivity(new Intent(this, LoginActivity.class));
			finish();
			return;
		}
		if (user.isEmailVerified()) {
			startActivity(new Intent(this, LoginActivity.class));
			finish();
			return;
		}
		
		btnVerify = findViewById(R.id.btnVerify);
		sendVerificationMessage();
		
		btnVerify.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View view) {
				sendVerificationMessage();
				
			}
		});
		
	}
	
	private void startCountDownTimer() {
		btnVerify.setEnabled(false);
		btnVerify.setClickable(false);
		if (resendTimer != null) {
			resendTimer.cancel();
		}
		resendTimer = new CountDownTimer(60000, 1000) {
			@Override
			public void onTick(long l) {
				btnVerify.setText(String.valueOf(l / 1000));
			}
			
			@Override
			public void onFinish() {
				btnVerify.setEnabled(true);
				btnVerify.setClickable(true);
				btnVerify.setText(R.string.resend_verification_email);
				
			}
		};
		resendTimer.start();
	}
	
	private void sendVerificationMessage() {
		final FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
		if (user == null) {
			startActivity(new Intent(this, LoginActivity.class));
			finish();
			return;
		}
		if (user.isEmailVerified()) {
			startActivity(new Intent(this, LoginActivity.class));
			finish();
			return;
		}
		String languageCode = LocaleUtils.getAppLanguage();
		if (languageCode == null || languageCode.trim().isEmpty()) {
			languageCode = "en";
		}
		FirebaseAuth.getInstance().setLanguageCode(languageCode);
		btnVerify.setEnabled(false);
		btnVerify.setClickable(false);
		btnVerify.setText(R.string.loading);
		user.sendEmailVerification().addOnCompleteListener(new OnCompleteListener<Void>() {
			@Override
			public void onComplete(@NonNull Task<Void> task) {
				if (task.isSuccessful()) {
					Toast.makeText(AccountVerificationActivity.this, getString(R.string.verification_email_sent_it_may_be_within_your_drafts), Toast.LENGTH_LONG).show();
					startCountDownTimer();
				} else {
					Log.w(TAG, "sendEmailVerification failed for " + user.getEmail(), task.getException());
					btnVerify.setEnabled(true);
					btnVerify.setClickable(true);
					btnVerify.setText(R.string.resend_verification_email);
					String message = getString(R.string.verification_email_failed);
					if (task.getException() != null && task.getException().getMessage() != null) {
						message = message + ": " + task.getException().getMessage();
					}
					Toast.makeText(AccountVerificationActivity.this, message, Toast.LENGTH_LONG).show();
				}
			}
		});
	}

	@Override
	protected void onDestroy() {
		super.onDestroy();
		if (resendTimer != null) {
			resendTimer.cancel();
		}
	}
	
	
}
