package com.mansourappdevelopment.androidapp.kidsafe.fragments;

import android.content.Context;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.Query;
import com.google.firebase.database.ValueEventListener;
import com.mansourappdevelopment.androidapp.kidsafe.R;
import com.mansourappdevelopment.androidapp.kidsafe.activities.ChildDetailsActivity;
import com.mansourappdevelopment.androidapp.kidsafe.activities.ParentSignedInActivity;
import com.mansourappdevelopment.androidapp.kidsafe.adapters.AppAdapter;
import com.mansourappdevelopment.androidapp.kidsafe.interfaces.OnAppClickListener;
import com.mansourappdevelopment.androidapp.kidsafe.models.App;

import java.util.ArrayList;
import java.util.HashMap;

import static com.mansourappdevelopment.androidapp.kidsafe.activities.ParentSignedInActivity.CHILD_EMAIL_EXTRA;

public class AppsFragment extends Fragment implements OnAppClickListener {
	public static final String TAG = "AppsFragmentTAG";
	private FirebaseDatabase firebaseDatabase;
	private DatabaseReference databaseReference;
	private ArrayList<App> apps = new ArrayList<>();
	private AppAdapter appAdapter;
	private RecyclerView recyclerViewApps;
	private Context context;
	private String childEmail;
	private String childUid;
	private ValueEventListener appsListener;

	@Nullable
	@Override
	public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
		return inflater.inflate(R.layout.fragment_apps, container, false);
	}

	@Override
	public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
		super.onViewCreated(view, savedInstanceState);
		context = getContext();
		firebaseDatabase = FirebaseDatabase.getInstance();
		databaseReference = firebaseDatabase.getReference("users");

		recyclerViewApps = view.findViewById(R.id.recyclerViewApps);
		recyclerViewApps.setHasFixedSize(true);
		recyclerViewApps.setLayoutManager(new LinearLayoutManager(getContext()));

		if (getActivity() instanceof ChildDetailsActivity) {
			childEmail = ((ChildDetailsActivity) getActivity()).getSelectedChildEmail();
		} else {
			Bundle bundle = getActivity().getIntent().getExtras();
			if (bundle != null) {
			childEmail = bundle.getString(CHILD_EMAIL_EXTRA);
			}
		}

		appAdapter = new AppAdapter(context, apps);
		appAdapter.setOnAppClickListener(this);
		recyclerViewApps.setAdapter(appAdapter);

		resolveChildUidAndListen();
	}

	private void resolveChildUidAndListen() {
		if (childEmail == null || childEmail.isEmpty()) {
			Log.w(TAG, "resolveChildUidAndListen: childEmail is null");
			return;
		}
		Query emailQuery = databaseReference.child("childs").orderByChild("email").equalTo(childEmail);
		emailQuery.addListenerForSingleValueEvent(new ValueEventListener() {
			@Override
			public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
				if (!dataSnapshot.exists()) return;
				DataSnapshot nodeShot = dataSnapshot.getChildren().iterator().next();
				childUid = nodeShot.getKey();
				startAppsListener();
			}

			@Override
			public void onCancelled(@NonNull DatabaseError databaseError) {
				Log.w(TAG, "resolveChildUidAndListen onCancelled: " + databaseError.getMessage());
			}
		});
	}

	private void startAppsListener() {
		DatabaseReference appsRef = databaseReference.child("childs").child(childUid).child("apps");
		appsListener = new ValueEventListener() {
			@Override
			public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
				ArrayList<App> updated = new ArrayList<>();
				for (DataSnapshot snap : dataSnapshot.getChildren()) {
					App app = snap.getValue(App.class);
					if (app != null && app.getPackageName() != null) {
						updated.add(app);
					}
				}
				apps.clear();
				apps.addAll(updated);
				appAdapter.notifyDataSetChanged();
			}

			@Override
			public void onCancelled(@NonNull DatabaseError databaseError) {
				Log.w(TAG, "startAppsListener onCancelled: " + databaseError.getMessage());
			}
		};
		appsRef.addValueEventListener(appsListener);
	}

	@Override
	public void onDestroyView() {
		super.onDestroyView();
		if (childUid != null && appsListener != null) {
			databaseReference.child("childs").child(childUid).child("apps").removeEventListener(appsListener);
		}
	}

	@Override
	public void onItemClick(final String packageName, String appName, boolean blocked) {
		if (childUid == null || childUid.isEmpty()) {
			Toast.makeText(context, "Device not ready, please wait", Toast.LENGTH_SHORT).show();
			return;
		}
		String label = blocked ? "blocked" : "unblocked";
		Toast.makeText(context, appName + " " + label, Toast.LENGTH_SHORT).show();
		updateAppState(packageName, blocked);
		updateBlockedPackagePolicy(packageName, blocked);
	}

	private void updateAppState(final String packageName, final boolean blocked) {
		if (childUid == null) return;
		DatabaseReference appsRef = databaseReference.child("childs").child(childUid).child("apps");
		Query query = appsRef.orderByChild("packageName").equalTo(packageName);
		query.addListenerForSingleValueEvent(new ValueEventListener() {
			@Override
			public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
				if (!dataSnapshot.exists()) {
					Log.w(TAG, "updateAppState: package not found in Firebase: " + packageName);
					return;
				}
				DataSnapshot snapshot = dataSnapshot.getChildren().iterator().next();
				HashMap<String, Object> update = new HashMap<>();
				update.put("blocked", blocked);
				snapshot.getRef().updateChildren(update);
				Log.i(TAG, "updateAppState: " + packageName + " blocked=" + blocked);
			}

			@Override
			public void onCancelled(@NonNull DatabaseError databaseError) {
				Log.w(TAG, "updateAppState onCancelled: " + databaseError.getMessage());
			}
		});
	}

	private void updateBlockedPackagePolicy(final String packageName, final boolean blocked) {
		if (childUid == null) return;
		final DatabaseReference policyRef = databaseReference.child("childs").child(childUid).child("policy");
		policyRef.child("blockedAppPackages").addListenerForSingleValueEvent(new ValueEventListener() {
			@Override
			public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
				ArrayList<String> packages = new ArrayList<>();
				for (DataSnapshot snapshot : dataSnapshot.getChildren()) {
					String value = snapshot.getValue(String.class);
					if (value != null && !value.isEmpty() && !packages.contains(value)) {
						packages.add(value);
					}
				}
				if (blocked && !packages.contains(packageName)) {
					packages.add(packageName);
				} else if (!blocked) {
					packages.remove(packageName);
				}
				HashMap<String, Object> update = new HashMap<>();
				update.put("blockedAppPackages", packages);
				update.put("updatedAt", System.currentTimeMillis());
				policyRef.updateChildren(update);
			}

			@Override
			public void onCancelled(@NonNull DatabaseError databaseError) {
				Log.w(TAG, "updateBlockedPackagePolicy onCancelled: " + databaseError.getMessage());
			}
		});
	}
}
