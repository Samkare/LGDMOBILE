package com.mansourappdevelopment.androidapp.kidsafe.adapters;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.mansourappdevelopment.androidapp.kidsafe.R;
import com.mansourappdevelopment.androidapp.kidsafe.interfaces.OnChildClickListener;
import com.mansourappdevelopment.androidapp.kidsafe.models.Child;
import com.mansourappdevelopment.androidapp.kidsafe.models.DeviceInfo;
import com.mansourappdevelopment.androidapp.kidsafe.models.EnrollmentStatus;
import com.squareup.picasso.Picasso;

import java.util.ArrayList;

import de.hdodenhof.circleimageview.CircleImageView;

public class ChildAdapter extends RecyclerView.Adapter<ChildAdapter.ChildAdapterViewHolder> {
	private static final long CONNECTED_WINDOW_MS = 2L * 60L * 1000L;
	private Context context;
	private ArrayList<Child> childs;
	private OnChildClickListener onChildClickListener;

	public ChildAdapter(Context context, ArrayList<Child> childs) {
		this.context = context;
		this.childs = childs;
	}

	public void setOnChildClickListener(OnChildClickListener listener) {
		this.onChildClickListener = listener;
	}

	@NonNull
	@Override
	public ChildAdapterViewHolder onCreateViewHolder(@NonNull ViewGroup viewGroup, int i) {
		View view = LayoutInflater.from(context).inflate(R.layout.card_child, viewGroup, false);
		return new ChildAdapterViewHolder(view);
	}

	@Override
	public void onBindViewHolder(@NonNull final ChildAdapterViewHolder holder, int i) {
		Child child = childs.get(i);
		holder.txtChildName.setText(child.getName());
		bindCompliance(holder, child);

		if (child.getScreenLock() != null) {
			holder.switchLockPhone.setChecked(child.getScreenLock().isLocked());
		}
		Picasso.get().load(child.getProfileImage()).placeholder(R.drawable.ic_profile_image).error(R.drawable.ic_profile_image).into(holder.imgChild);
		if (child.isAppDeleted()) {
			holder.layoutDeletedApp.setVisibility(View.VISIBLE);
			holder.txtDeletedApp.setText(child.getName() + " " + context.getResources().getString(R.string.deleted_the_app));
			holder.imgChild.setEnabled(false);
			holder.txtChildName.setEnabled(false);
			holder.switchLockPhone.setEnabled(false);
			holder.switchLockPhone.setClickable(false);
		} else {
			holder.layoutDeletedApp.setVisibility(View.GONE);
			holder.imgChild.setEnabled(true);
			holder.txtChildName.setEnabled(true);
			holder.switchLockPhone.setEnabled(true);
			holder.switchLockPhone.setClickable(true);
		}
	}

	private void bindCompliance(ChildAdapterViewHolder holder, Child child) {
		EnrollmentStatus enrollmentStatus = child.getEnrollmentStatus();
		DeviceInfo deviceInfo = child.getDeviceInfo();
		String enrollmentText = context.getString(R.string.enrollment_pending);
		if (enrollmentStatus != null) {
			if (enrollmentStatus.isCompleted()) {
				enrollmentText = context.getString(R.string.enrollment_completed);
			} else if (enrollmentStatus.isEnrolled()) {
				enrollmentText = context.getString(R.string.enrollment_in_progress);
			}
		}
		holder.txtEnrollmentStatus.setText(enrollmentText);

		String deviceSummary = context.getString(R.string.device_info_waiting);
		if (deviceInfo != null) {
			String batteryValue = deviceInfo.getBatteryLevel() >= 0 ? deviceInfo.getBatteryLevel() + "%" : context.getString(R.string.na_short);
			String syncValue = getConnectionStatus(deviceInfo.getLastSyncAt());
			String modelValue = deviceInfo.getModel() != null ? deviceInfo.getModel() : context.getString(R.string.na_short);
			deviceSummary = modelValue + " - " + context.getString(R.string.battery_label) + " " + batteryValue + " - " + syncValue;
		}
		holder.txtDeviceSummary.setText(deviceSummary);

		String complianceText = context.getString(R.string.compliance_attention_needed);
		if (deviceInfo != null && enrollmentStatus != null) {
			boolean compliant = enrollmentStatus.isCompleted()
					&& enrollmentStatus.isDeviceAdminEnabled()
					&& enrollmentStatus.isLocationGranted()
					&& enrollmentStatus.isOverlayGranted()
					&& enrollmentStatus.isUsageAccessGranted()
					&& deviceInfo.isDeviceAdminEnabled();
			complianceText = compliant ? context.getString(R.string.compliance_ok) : context.getString(R.string.compliance_attention_needed);
		}
		holder.txtComplianceStatus.setText(complianceText);
	}

	private String getConnectionStatus(long lastSyncAt) {
		if (lastSyncAt <= 0) {
			return context.getString(R.string.device_sync_pending);
		}
		long age = System.currentTimeMillis() - lastSyncAt;
		return age <= CONNECTED_WINDOW_MS ? context.getString(R.string.connected) : context.getString(R.string.disconnected);
	}

	@Override
	public int getItemCount() {
		return childs.size();
	}

	public class ChildAdapterViewHolder extends RecyclerView.ViewHolder {
		private CircleImageView imgChild;
		private TextView txtChildName;
		private Switch switchWebFilter;
		private Switch switchLockPhone;
		private LinearLayout layoutDeletedApp;
		private TextView txtDeletedApp;
		private TextView txtEnrollmentStatus;
		private TextView txtDeviceSummary;
		private TextView txtComplianceStatus;

		public ChildAdapterViewHolder(@NonNull View itemView) {
			super(itemView);
			imgChild = itemView.findViewById(R.id.imgChild);
			txtChildName = itemView.findViewById(R.id.txtChildName);
			txtEnrollmentStatus = itemView.findViewById(R.id.txtEnrollmentStatus);
			txtDeviceSummary = itemView.findViewById(R.id.txtDeviceSummary);
			txtComplianceStatus = itemView.findViewById(R.id.txtComplianceStatus);
			switchWebFilter = itemView.findViewById(R.id.switchWebFilter);
			switchWebFilter.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
				@Override
				public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
					if (buttonView.isPressed()) {
						int position = getAdapterPosition();
						onChildClickListener.onWebFilterClick(isChecked, childs.get(position));
					}
				}
			});

			itemView.setOnClickListener(new View.OnClickListener() {
				@Override
				public void onClick(View v) {
					if (onChildClickListener != null) {
						int position = getAdapterPosition();
						if (position != RecyclerView.NO_POSITION) {
							onChildClickListener.onItemClick(position);
						}
					}
				}
			});

			switchLockPhone = itemView.findViewById(R.id.switchLockPhone);
			switchLockPhone.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
				@Override
				public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
					if (buttonView.isPressed()) {
						int position = getAdapterPosition();
						onChildClickListener.onBtnLockClick(isChecked, childs.get(position));
					}
				}
			});

			layoutDeletedApp = itemView.findViewById(R.id.layoutDeletedApp);
			layoutDeletedApp.setVisibility(View.GONE);
			txtDeletedApp = itemView.findViewById(R.id.txtDeletedApp);
		}
	}
}
