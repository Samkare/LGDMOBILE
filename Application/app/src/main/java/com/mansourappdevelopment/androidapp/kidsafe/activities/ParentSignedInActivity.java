package com.mansourappdevelopment.androidapp.kidsafe.activities;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.FragmentManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.Query;
import com.google.firebase.database.ValueEventListener;
import com.mansourappdevelopment.androidapp.kidsafe.R;
import com.mansourappdevelopment.androidapp.kidsafe.adapters.ChildAdapter;
import com.mansourappdevelopment.androidapp.kidsafe.dialogfragments.PhoneLockDialogFragment;
import com.mansourappdevelopment.androidapp.kidsafe.interfaces.OnChildClickListener;
import com.mansourappdevelopment.androidapp.kidsafe.models.Child;
import com.mansourappdevelopment.androidapp.kidsafe.models.Enrollment;
import com.mansourappdevelopment.androidapp.kidsafe.models.Parent;
import com.mansourappdevelopment.androidapp.kidsafe.models.ScreenLock;
import com.mansourappdevelopment.androidapp.kidsafe.models.User;
import com.mansourappdevelopment.androidapp.kidsafe.utils.Constant;
import com.squareup.picasso.Picasso;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.Random;

import de.hdodenhof.circleimageview.CircleImageView;

public class ParentSignedInActivity extends AppCompatActivity implements OnChildClickListener {
	public static final String TAG = "ParentActivityTAG";
	public static final String APPS_EXTRA = "com.mansourappdevelopment.androidapp.kidsafe.activities.APPS_EXTRA";
	public static final String CHILD_NAME_EXTRA = "com.mansourappdevelopment.androidapp.kidsafe.activities.CHILD_NAME_EXTRA";
	public static final String CHILD_EMAIL_EXTRA = "com.mansourappdevelopment.androidapp.kidsafe.activities.CHILD_EMAIL_EXTRA";
	public static final String PARENT_EMAIL_EXTRA = "com.mansourappdevelopment.androidapp.kidsafe.activities.PARENT_EMAIL_EXTRA";
	public static final String CHILD_IMG_EXTRA = "com.mansourappdevelopment.androidapp.kidsafe.activities.CHILD_IMG_EXTRA";
	public static final String CHILD_MESSAGES_EXTRA = "com.mansourappdevelopment.androidapp.kidsafe.activities.CHILD_MESSAGES_EXTRA";
	public static final String CHILD_CALLS_EXTRA = "com.mansourappdevelopment.androidapp.kidsafe.activities.CHILD_CALLS_EXTRA";
	private RecyclerView recyclerViewChilds;
	private ChildAdapter childAdapter;
	private ArrayList<Child> childs;
	private CircleImageView imgParent;
	private TextView txtParentName;
	//private TextView txtChildCount;
	private ProgressBar progressBar;
	private ImageButton btnBack;
	private ImageButton btnSettings;
	private TextView txtTitle;
	private FrameLayout toolbar;
	private TextView txtNoKids;
	private TextView txtEnrollmentCode;
	private LinearLayout linearLayout;
	private Button btnGenerateEnrollmentCode;
	private FirebaseAuth auth;
	private FirebaseUser user;
	private FirebaseDatabase firebaseDatabase;
	private DatabaseReference databaseReference;
	private String childEmail;
	private String activeEnrollmentCode;
	
	@Override
	protected void onCreate(Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
		setContentView(R.layout.activity_parent_signed_in);
		
		auth = FirebaseAuth.getInstance();
		user = auth.getCurrentUser();
		firebaseDatabase = FirebaseDatabase.getInstance();
		databaseReference = firebaseDatabase.getReference("users");
		
		imgParent = findViewById(R.id.imgParent);
		txtParentName = findViewById(R.id.txtParentName);
		txtEnrollmentCode = findViewById(R.id.txtEnrollmentCode);
		btnGenerateEnrollmentCode = findViewById(R.id.btnGenerateEnrollmentCode);
		btnGenerateEnrollmentCode.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View v) {
				generateEnrollmentCode();
			}
		});
		//txtChildCount = findViewById(R.id.txtChildCount);
		linearLayout = findViewById(R.id.linearLayoutParentSignedInActivity);
		
		toolbar = findViewById(R.id.toolbar);
		progressBar = findViewById(R.id.progressBarParentSignedInActivity);
		progressBar.setVisibility(View.VISIBLE);
		linearLayout.setVisibility(View.GONE);
		toolbar.setVisibility(View.GONE);
		btnBack = findViewById(R.id.btnBack);
		btnBack.setImageDrawable(getResources().getDrawable(R.drawable.ic_home_));
		btnSettings = findViewById(R.id.btnSettings);
		btnSettings.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View v) {
				Intent intent = new Intent(ParentSignedInActivity.this, SettingsActivity.class);
				startActivity(intent);
			}
		});
		txtTitle = findViewById(R.id.txtTitle);
		txtTitle.setText(getString(R.string.home));
		
		txtNoKids = findViewById(R.id.txtNoKids);
		
		recyclerViewChilds = findViewById(R.id.recyclerViewChilds);
		recyclerViewChilds.setHasFixedSize(true);
		recyclerViewChilds.setLayoutManager(new LinearLayoutManager(this));
		String parentEmail = user.getEmail();
		Log.i(TAG, "onCreate: user:" + user.getEmail());
		Log.i(TAG, "onCreate: user:" + user.getUid());
		loadActiveEnrollmentCode();
		getChilds();
		getParentData(parentEmail);
		
	}

	private void loadActiveEnrollmentCode() {
		databaseReference.child("enrollments").addValueEventListener(new ValueEventListener() {
			@Override
			public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
				activeEnrollmentCode = null;
				for (DataSnapshot snapshot : dataSnapshot.getChildren()) {
					Enrollment enrollment = snapshot.getValue(Enrollment.class);
					if (enrollment != null
							&& user.getUid().equals(enrollment.getParentUid())
							&& Constant.ENROLLMENT_PENDING.equals(enrollment.getStatus())) {
						if (isEnrollmentActive(enrollment)) {
						activeEnrollmentCode = enrollment.getCode();
						break;
						} else {
							snapshot.getRef().removeValue();
						}
					}
				}
				updateEnrollmentCodeText();
			}

			@Override
			public void onCancelled(@NonNull DatabaseError databaseError) {
				updateEnrollmentCodeText();
			}
		});
	}

	private void updateEnrollmentCodeText() {
		if (activeEnrollmentCode == null || activeEnrollmentCode.isEmpty()) {
			txtEnrollmentCode.setText(getString(R.string.no_active_enrollment_code));
		} else {
			txtEnrollmentCode.setText(getString(R.string.current_enrollment_code, activeEnrollmentCode));
		}
	}

	private void generateEnrollmentCode() {
		expireOtherPendingCodes();
		final String code = createEnrollmentCode();
		Enrollment enrollment = new Enrollment(code, user.getUid(), user.getEmail(), Constant.ENROLLMENT_PENDING, System.currentTimeMillis());
		databaseReference.child("enrollments").child(code).setValue(enrollment);
		activeEnrollmentCode = code;
		updateEnrollmentCodeText();
		writeAuditLog("enrollment_code_generated", null, code);
		Toast.makeText(this, getString(R.string.enrollment_code_created), Toast.LENGTH_SHORT).show();
	}

	private void expireOtherPendingCodes() {
		databaseReference.child("enrollments").addListenerForSingleValueEvent(new ValueEventListener() {
			@Override
			public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
				for (DataSnapshot snapshot : dataSnapshot.getChildren()) {
					Enrollment enrollment = snapshot.getValue(Enrollment.class);
					if (enrollment != null
							&& user.getUid().equals(enrollment.getParentUid())
							&& Constant.ENROLLMENT_PENDING.equals(enrollment.getStatus())) {
						snapshot.getRef().removeValue();
					}
				}
			}

			@Override
			public void onCancelled(@NonNull DatabaseError databaseError) {
			}
		});
	}

	private boolean isEnrollmentActive(Enrollment enrollment) {
		return enrollment.getCreatedAt() > 0 && (System.currentTimeMillis() - enrollment.getCreatedAt()) <= Constant.ENROLLMENT_VALIDITY_MS;
	}

	private void writeAuditLog(String action, String childUidValue, String detail) {
		String key = databaseReference.child("auditLogs").push().getKey();
		if (key == null) {
			return;
		}
		HashMap<String, Object> log = new HashMap<>();
		log.put("action", action);
		log.put("actorUid", user.getUid());
		log.put("parentUid", user.getUid());
		log.put("childUid", childUidValue);
		log.put("detail", detail);
		log.put("createdAt", System.currentTimeMillis());
		databaseReference.child("auditLogs").child(key).setValue(log);
	}

	private String createEnrollmentCode() {
		Random random = new Random();
		StringBuilder builder = new StringBuilder("KID");
		for (int i = 0; i < 6; i++) {
			builder.append(Integer.toString(random.nextInt(36), 36).toUpperCase(Locale.US));
		}
		return builder.toString();
	}
	
	public void getChilds() {
		Query query = databaseReference.child("childs").orderByChild("parentUid").equalTo(user.getUid());
		query.addValueEventListener(new ValueEventListener() {
			@Override
			public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
				handleChildrenSnapshot(dataSnapshot);
			}
			
			@Override
			public void onCancelled(@NonNull DatabaseError databaseError) {
				txtNoKids.setVisibility(View.VISIBLE);
				recyclerViewChilds.setVisibility(View.GONE);
			}
		});
	}

	private void handleChildrenSnapshot(DataSnapshot dataSnapshot) {
		if (dataSnapshot.exists()) {
			childs = new ArrayList<>();
			for (DataSnapshot child : dataSnapshot.getChildren()) {
				childs.add(child.getValue(Child.class));
			}
			txtNoKids.setVisibility(View.GONE);
			recyclerViewChilds.setVisibility(View.VISIBLE);
			initializeAdapter();
		} else {
			loadChildrenByParentEmail();
		}
	}

	private void loadChildrenByParentEmail() {
		Query fallbackQuery = databaseReference.child("childs").orderByChild("parentEmail").equalTo(user.getEmail());
		fallbackQuery.addListenerForSingleValueEvent(new ValueEventListener() {
			@Override
			public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
				if (dataSnapshot.exists()) {
					childs = new ArrayList<>();
					for (DataSnapshot child : dataSnapshot.getChildren()) {
						DataSnapshot childSnapshot = child;
						Child childValue = childSnapshot.getValue(Child.class);
						if (childValue != null && (childValue.getParentUid() == null || childValue.getParentUid().isEmpty())) {
							childSnapshot.getRef().child("parentUid").setValue(user.getUid());
						}
						childs.add(childValue);
					}
					txtNoKids.setVisibility(View.GONE);
					recyclerViewChilds.setVisibility(View.VISIBLE);
					initializeAdapter();
				} else {
					txtNoKids.setVisibility(View.VISIBLE);
					recyclerViewChilds.setVisibility(View.GONE);
				}
			}

			@Override
			public void onCancelled(@NonNull DatabaseError databaseError) {
				txtNoKids.setVisibility(View.VISIBLE);
				recyclerViewChilds.setVisibility(View.GONE);
			}
		});
	}
	
	public void initializeAdapter() {
		childAdapter = new ChildAdapter(this, childs);
		childAdapter.setOnChildClickListener(this);
		recyclerViewChilds.setAdapter(childAdapter);
	}
	
	public void getParentData(String parentEmail) {
		Query query = databaseReference.child("parents").orderByChild("email").equalTo(parentEmail);
		query.addValueEventListener(new ValueEventListener() {
			@Override
			public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
				if (dataSnapshot.exists()) {
					DataSnapshot nodeShot = dataSnapshot.getChildren().iterator().next();
					//String key = dataSnapshot.getKey();
					Parent parent = nodeShot.getValue(Parent.class);
					String parentName = parent.getName();
					String profileImageUrl = parent.getProfileImage();
					Picasso.get().load(profileImageUrl).placeholder(R.drawable.ic_profile_image).error(R.drawable.ic_profile_image).into(imgParent);
					progressBar.setVisibility(View.GONE);
					linearLayout.setVisibility(View.VISIBLE);
					toolbar.setVisibility(View.VISIBLE);
					txtParentName.setText(parentName);
				}
				
			}
			
			@Override
			public void onCancelled(@NonNull DatabaseError databaseError) {
			
			}
		});
		
	}
	
	@Override
	public void onItemClick(/*View view, */int position) {
		Child child = childs.get(position);
		if (!child.isAppDeleted()) {
			Intent intent = new Intent(this, ChildDetailsActivity.class);
			intent.putExtra(APPS_EXTRA, child.getApps());
			intent.putExtra(PARENT_EMAIL_EXTRA, user.getEmail());
			intent.putExtra(CHILD_NAME_EXTRA, child.getName());
			intent.putExtra(CHILD_EMAIL_EXTRA, child.getEmail());
			intent.putExtra(CHILD_MESSAGES_EXTRA, child.getMessages());
			intent.putExtra(CHILD_CALLS_EXTRA, child.getCalls());
			intent.putExtra(Constant.CHILD_CONTACTS_EXTRA, child.getContacts());
			startActivity(intent);
		}
	}
	
	@Override
	public void onWebFilterClick(boolean checked, User child) {
		String childEmail = child.getEmail();
		if (checked) {
			Toast.makeText(this, getString(R.string.web_filter_enabled), Toast.LENGTH_SHORT).show();
			Query query = databaseReference.child("childs").orderByChild("email").equalTo(childEmail);
			query.addListenerForSingleValueEvent(new ValueEventListener() {
				@Override
				public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
					if (dataSnapshot.exists()) {
						DataSnapshot nodeShot = dataSnapshot.getChildren().iterator().next();
						nodeShot.getRef().child("webFilter").setValue(true);
					}
				}
				
				@Override
				public void onCancelled(@NonNull DatabaseError databaseError) {
				
				}
			});
		} else {
			Toast.makeText(this, getString(R.string.web_filter_disabled), Toast.LENGTH_SHORT).show();
			Query query = databaseReference.child("childs").orderByChild("email").equalTo(childEmail);
			query.addListenerForSingleValueEvent(new ValueEventListener() {
				@Override
				public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
					if (dataSnapshot.exists()) {
						DataSnapshot nodeShot = dataSnapshot.getChildren().iterator().next();
						nodeShot.getRef().child("webFilter").setValue(false);
					}
				}
				
				@Override
				public void onCancelled(@NonNull DatabaseError databaseError) {
				
				}
			});
		}
		
	}
	
	@Override
	public void onBtnLockClick(boolean checked, User child) {
		childEmail = child.getEmail();
		if (checked) {
			FragmentManager fragmentManager = getSupportFragmentManager();
			PhoneLockDialogFragment phoneLockDialogFragment = new PhoneLockDialogFragment();
			Bundle bundle = new Bundle();
			bundle.putString(Constant.CHILD_NAME_EXTRA, child.getName());
			phoneLockDialogFragment.setArguments(bundle);
			phoneLockDialogFragment.setCancelable(false);
			phoneLockDialogFragment.show(fragmentManager, "PhoneLockDialogFragment");
		} else {
			Toast.makeText(this, getString(R.string.phone_unlocked), Toast.LENGTH_SHORT).show();
			ScreenLock screenLock = new ScreenLock(0, 0, false);
			updatePhoneLock(screenLock);
		}
	}
	
	@Override
	public void onLockPhoneSet(int hours, int minutes) {
		if (hours == 0 && minutes == 0) {
			Toast.makeText(this, getString(R.string.phone_locked), Toast.LENGTH_SHORT).show();
		} else {
			Toast.makeText(this, getString(R.string.lock_timer_set_after) + " " + hours + " " + getString(R.string.hours) + " " + getString(R.string.and) + " " + minutes + " " + getString(R.string.minutes), Toast.LENGTH_SHORT).show();
		}
		ScreenLock screenLock = new ScreenLock(hours, minutes, true);
		updatePhoneLock(screenLock);
	}
	
	@Override
	public void onLockCanceled() {
		//Toast.makeText(this, getString(R.string.canceled), Toast.LENGTH_SHORT).show();
		initializeAdapter();
	}

    /*@Override
    public void onLockDismiss() {
        //initializeAdapter();
    }*/
	
	private void updatePhoneLock(final ScreenLock screenLock) {
		Query childQuery = databaseReference.child("childs").orderByChild("email").equalTo(childEmail);
		childQuery.addListenerForSingleValueEvent(new ValueEventListener() {
			@Override
			public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
				if (dataSnapshot.exists()) {
					DataSnapshot nodeShot = dataSnapshot.getChildren().iterator().next();
					String uid = nodeShot.getKey();
					databaseReference.child("childs").child(uid).child("screenLock").setValue(screenLock);
				}
			}
			
			@Override
			public void onCancelled(@NonNull DatabaseError databaseError) {
			
			}
		});
		
		
	}
	
	@Override
	public void onBackPressed() {
		moveTaskToBack(true);
		//finishAffinity();
	}
}
