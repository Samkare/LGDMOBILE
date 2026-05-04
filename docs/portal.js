(function () {
    var firebaseConfig = {
        apiKey: "AIzaSyCHTVBDCdmnnr-3UMVQTy-R7mjUw_2dvGM",
        authDomain: "kidsafe-portal-lgdusa.firebaseapp.com",
        databaseURL: "https://kidsafe-portal-lgdusa-default-rtdb.firebaseio.com",
        projectId: "kidsafe-portal-lgdusa",
        storageBucket: "kidsafe-portal-lgdusa.firebasestorage.app",
        messagingSenderId: "417713884322",
        appId: "1:417713884322:web:9957c51e0df705b12a5bfb"
    };

    firebase.initializeApp(firebaseConfig);

    var db = firebase.database();
    var auth = firebase.auth();

    var state = {
        parentUid: null,
        parent: null,
        enrollments: [],
        children: [],
        auditLogs: [],
        notifications: [],
        commands: [],
        policyProfiles: [],
        selectedChildUid: null,
        selectedPolicyProfileId: null
    };

    var childCardTemplate = document.getElementById("childCardTemplate");
    var navItems = document.querySelectorAll(".nav-item");
    var sections = document.querySelectorAll(".section");
    var authScreen = document.getElementById("authScreen");
    var portalShell = document.getElementById("portalShell");
    var loginForm = document.getElementById("loginForm");
    var loginError = document.getElementById("loginError");
    var portalMessage = document.getElementById("portalMessage");
    var moduleCards = document.querySelectorAll(".module-card");
    var overviewOpenPolicies = document.getElementById("overviewOpenPolicies");
    var detachDeviceButton = document.getElementById("detachDeviceButton");
    var deleteDeviceButton = document.getElementById("deleteDeviceButton");
    var policyDetachDevice = document.getElementById("policyDetachDevice");
    var policyDeleteDevice = document.getElementById("policyDeleteDevice");
    var policyAllowOnlyModeInput = document.getElementById("policyAllowOnlyMode");
    var policyAppSearchInput = document.getElementById("policyAppSearch");
    var presetLgdOfficeOnlyButton = document.getElementById("presetLgdOfficeOnly");
    var presetWorkAppsButton = document.getElementById("presetWorkApps");
    var presetBlockSocialButton = document.getElementById("presetBlockSocial");
    var presetAllowAllAppsButton = document.getElementById("presetAllowAllApps");
    var presetClearRestrictionsButton = document.getElementById("presetClearRestrictions");
    var policyProfileNameInput = document.getElementById("policyProfileName");
    var newPolicyProfileButton = document.getElementById("newPolicyProfile");
    var savePolicyProfileButton = document.getElementById("savePolicyProfile");
    var applyPolicyProfileButton = document.getElementById("applyPolicyProfile");
    var commandButtons = {
        sync_now: document.getElementById("commandSyncNow"),
        refresh_apps: document.getElementById("commandRefreshApps"),
        lock_now: document.getElementById("commandLockNow"),
        unlock_now: document.getElementById("commandUnlockNow"),
        enable_kiosk: document.getElementById("commandEnableKiosk"),
        disable_kiosk: document.getElementById("commandDisableKiosk")
    };

    navItems.forEach(function (button) {
        button.addEventListener("click", function () {
            activateSection(button.getAttribute("data-section"));
        });
    });

    moduleCards.forEach(function (card) {
        card.addEventListener("click", function () {
            activateSection(card.getAttribute("data-section-target"));
        });
    });

    loginForm.addEventListener("submit", function (event) {
        event.preventDefault();
        loginError.textContent = "";
        auth.signInWithEmailAndPassword(
            document.getElementById("loginEmail").value.trim(),
            document.getElementById("loginPassword").value
        ).catch(function (error) {
            loginError.textContent = error.message;
        });
    });

    document.getElementById("signOutButton").addEventListener("click", function () {
        auth.signOut();
    });

    document.getElementById("generatePortalCode").addEventListener("click", function () {
        if (!state.parentUid) {
            return;
        }
        expirePendingCodes().then(function () {
            var code = generateCode();
            var payload = {
                code: code,
                parentUid: state.parentUid,
                parentEmail: state.parent ? state.parent.email || "" : "",
                status: "pending",
                createdAt: Date.now()
            };
            return db.ref("users/enrollments/" + code).set(payload).then(function () {
                return writeAuditLog("enrollment_code_generated", null, code);
            }).then(function () {
                setPortalMessage("Enrollment code generated: " + code);
            });
        }).catch(handleError);
    });

    document.getElementById("refreshPortalState").addEventListener("click", function () {
        if (state.parentUid) {
            bindParentData(state.parentUid);
            setPortalMessage("Portal data refreshed.");
        }
    });

    overviewOpenPolicies.addEventListener("click", function () {
        activateSection("policies");
    });

    detachDeviceButton.addEventListener("click", function () {
        detachSelectedDevice();
    });

    deleteDeviceButton.addEventListener("click", function () {
        deleteSelectedDevice();
    });

    policyDetachDevice.addEventListener("click", function () {
        detachSelectedDevice();
    });

    policyDeleteDevice.addEventListener("click", function () {
        deleteSelectedDevice();
    });

    newPolicyProfileButton.addEventListener("click", function () {
        clearPolicyProfileSelection();
        setPortalMessage("Policy profile form reset. Enter a profile name and save.");
    });

    savePolicyProfileButton.addEventListener("click", function () {
        savePolicyProfile();
    });

    applyPolicyProfileButton.addEventListener("click", function () {
        applySelectedPolicyProfile();
    });

    Object.keys(commandButtons).forEach(function (action) {
        commandButtons[action].addEventListener("click", function () {
            enqueueCommand(action);
        });
    });

    policyAppSearchInput.addEventListener("input", function () {
        renderAppList();
    });

    presetLgdOfficeOnlyButton.addEventListener("click", function () {
        applyAppPreset("lgd_office_only");
    });

    presetWorkAppsButton.addEventListener("click", function () {
        applyAppPreset("work_essentials");
    });

    presetBlockSocialButton.addEventListener("click", function () {
        applyAppPreset("block_social");
    });

    presetAllowAllAppsButton.addEventListener("click", function () {
        applyAppPreset("allow_all");
    });

    presetClearRestrictionsButton.addEventListener("click", function () {
        applyAppPreset("clear_all");
    });

    policyAllowOnlyModeInput.addEventListener("change", function () {
        var child = getSelectedChild();
        if (!child) {
            return;
        }
        var allowOnlyMode = policyAllowOnlyModeInput.checked;
        var updates = {
            ["policy/allowOnlyListedApps"]: allowOnlyMode,
            ["policy/updatedAt"]: Date.now()
        };
        var allowedPackages = ((child.policy || {}).allowedAppPackages || []).slice();
        var blockedPackages = ((child.policy || {}).blockedAppPackages || []).slice();
        (child.apps || []).forEach(function (app, index) {
            if (!app || !app.packageName) {
                return;
            }
            updates["apps/" + index + "/blocked"] = allowOnlyMode
                ? allowedPackages.indexOf(app.packageName) < 0
                : blockedPackages.indexOf(app.packageName) >= 0;
        });
        db.ref("users/childs/" + child.uid).update(updates).then(function () {
            return writeAuditLog("allow_only_mode_updated", child.uid, String(allowOnlyMode));
        }).then(function () {
            setPortalMessage(allowOnlyMode
                ? "Allow-only mode enabled. Only selected apps will work on this device."
                : "Allow-only mode disabled. Only manually restricted apps will be blocked.");
        }).catch(handleError);
    });

    document.getElementById("policyEditor").addEventListener("submit", function (event) {
        event.preventDefault();
        var child = getSelectedChild();
        if (!child) {
            return;
        }
        var dailyMinutes = Number(document.getElementById("policyScreenMinutes").value || 0);
        var geoFenceRadius = Number(document.getElementById("policyGeoFenceRadius").value || 0);
        var updates = {
            deviceLocked: document.getElementById("policyLockDevice").checked,
            blockedSettings: document.getElementById("policyBlockSettings").checked,
            blockedPlayStore: document.getElementById("policyBlockPlayStore").checked,
            blockedCamera: document.getElementById("policyBlockCamera").checked,
            blockedPackageInstaller: document.getElementById("policyBlockInstalls").checked,
            kioskModeEnabled: document.getElementById("policyKioskMode").checked,
            statusBarDisabled: document.getElementById("policyDisableStatusBar").checked,
            keyguardDisabled: document.getElementById("policyDisableKeyguard").checked,
            allowedAppPackages: getAllowedKioskPackages(child),
            blockedAppPackages: getBlockedAppPackagesFromEditor(),
            screenTimeEnabled: dailyMinutes > 0,
            dailyLimitMinutes: dailyMinutes,
            geoFenceRadius: geoFenceRadius,
            geoFenceEnabled: geoFenceRadius > 0,
            updatedAt: Date.now()
        };

        db.ref("users/childs/" + child.uid + "/policy").update(updates)
            .then(function () {
                return syncScreenTimeNode(child.uid, dailyMinutes);
            })
            .then(function () {
                return writeAuditLog("policy_updated", child.uid, JSON.stringify(updates));
            })
            .then(function () {
                setPortalMessage("Policy saved for " + child.name + ".");
            })
            .catch(handleError);
    });

    auth.onAuthStateChanged(function (user) {
        if (!user) {
            state.parentUid = null;
            state.parent = null;
            state.enrollments = [];
            state.children = [];
            state.auditLogs = [];
            state.policyProfiles = [];
            authScreen.classList.remove("hidden");
            portalShell.classList.add("hidden");
            return;
        }

        db.ref("users/parents/" + user.uid).once("value").then(function (snapshot) {
            if (!snapshot.exists()) {
                throw new Error("This account is not registered as an administrator.");
            }
            state.parentUid = user.uid;
            state.parent = snapshot.val();
            authScreen.classList.add("hidden");
            portalShell.classList.remove("hidden");
            bindParentData(user.uid);
        }).catch(function (error) {
            loginError.textContent = error.message;
            auth.signOut();
        });
    });

    function bindParentData(parentUid) {
        db.ref("users/parents/" + parentUid).on("value", function (snapshot) {
            state.parent = snapshot.val() || {};
            render();
        });

        db.ref("users/childs").orderByChild("parentUid").equalTo(parentUid).on("value", function (snapshot) {
            var children = [];
            var notifications = [];
            var commands = [];
            snapshot.forEach(function (childSnapshot) {
                var child = childSnapshot.val() || {};
                child.uid = childSnapshot.key;
                if (child.notifications) {
                    Object.keys(child.notifications).forEach(function (notificationId) {
                        var entry = child.notifications[notificationId] || {};
                        entry.id = notificationId;
                        entry.childUid = child.uid;
                        entry.childName = child.name || "Device";
                        notifications.push(entry);
                    });
                }
                if (child.commands) {
                    Object.keys(child.commands).forEach(function (commandId) {
                        var command = child.commands[commandId] || {};
                        command.id = commandId;
                        command.childUid = child.uid;
                        command.childName = child.name || "Device";
                        commands.push(command);
                    });
                }
                children.push(child);
            });
            state.children = children;
            state.notifications = notifications.sort(function (a, b) {
                return (b.postedAt || 0) - (a.postedAt || 0);
            }).slice(0, 100);
            state.commands = commands.sort(function (a, b) {
                return (b.createdAt || 0) - (a.createdAt || 0);
            }).slice(0, 100);
            if (!state.selectedChildUid && children.length) {
                state.selectedChildUid = children[0].uid;
            }
            if (state.selectedChildUid && !children.find(function (child) { return child.uid === state.selectedChildUid; })) {
                state.selectedChildUid = children.length ? children[0].uid : null;
            }
            render();
        });

        db.ref("users/enrollments").on("value", function (snapshot) {
            var enrollments = [];
            snapshot.forEach(function (entrySnapshot) {
                var entry = entrySnapshot.val() || {};
                if (entry.parentUid === parentUid) {
                    entry.id = entrySnapshot.key;
                    enrollments.push(entry);
                }
            });
            state.enrollments = enrollments.sort(function (a, b) {
                return (b.createdAt || 0) - (a.createdAt || 0);
            });
            render();
        });

        db.ref("users/auditLogs").on("value", function (snapshot) {
            var auditLogs = [];
            snapshot.forEach(function (entrySnapshot) {
                var entry = entrySnapshot.val() || {};
                if (entry.parentUid === parentUid || entry.actorUid === parentUid) {
                    auditLogs.push(entry);
                }
            });
            state.auditLogs = auditLogs.sort(function (a, b) {
                return (b.createdAt || 0) - (a.createdAt || 0);
            }).slice(0, 100);
            render();
        });

        db.ref("users/parents/" + parentUid + "/policyProfiles").on("value", function (snapshot) {
            var profiles = [];
            snapshot.forEach(function (profileSnapshot) {
                var profile = profileSnapshot.val() || {};
                profile.id = profileSnapshot.key;
                profiles.push(profile);
            });
            state.policyProfiles = profiles.sort(function (a, b) {
                return (b.updatedAt || b.createdAt || 0) - (a.updatedAt || a.createdAt || 0);
            });
            if (state.selectedPolicyProfileId && !profiles.find(function (profile) { return profile.id === state.selectedPolicyProfileId; })) {
                state.selectedPolicyProfileId = null;
            }
            render();
        });
    }

    function getSelectedChild() {
        return state.children.find(function (child) {
            return child.uid === state.selectedChildUid;
        });
    }

    function activateSection(sectionName) {
        navItems.forEach(function (item) {
            item.classList.toggle("active", item.getAttribute("data-section") === sectionName);
        });
        moduleCards.forEach(function (card) {
            card.classList.toggle("active", card.getAttribute("data-section-target") === sectionName);
        });
        sections.forEach(function (section) {
            section.classList.toggle("active", section.id === "section-" + sectionName);
        });
    }

    function render() {
        document.getElementById("parentName").textContent = state.parent && state.parent.name ? state.parent.name : "Administrator";
        document.getElementById("statChildren").textContent = state.children.length;
        document.getElementById("statCompliant").textContent = state.children.filter(function (child) {
            return isChildCompliant(child);
        }).length;
        document.getElementById("statCodes").textContent = state.enrollments.filter(function (entry) {
            return entry.status === "pending" && isEnrollmentActive(entry);
        }).length;
        document.getElementById("statPolicyChanges").textContent = state.auditLogs.filter(function (entry) {
            return (entry.action || "").indexOf("policy") >= 0 || (entry.action || "").indexOf("screen_time") >= 0;
        }).length;

        renderEnrollmentLists();
        renderAlerts();
        renderChildren();
        renderDeviceDetails();
        renderPolicyList();
        renderOverviewDeviceList();
        renderOverviewDeviceSummary();
        renderPolicyEditor();
        renderAppList();
        renderBlockedAppsSummary();
        renderPolicyProfiles();
        renderCommandList();
        renderCommandTimeline();
        renderNotifications();
        renderAuditTimeline();
    }

    function renderEnrollmentLists() {
        var lists = [
            document.getElementById("overviewEnrollmentList"),
            document.getElementById("enrollmentQueue")
        ];
        lists.forEach(function (list) {
            list.innerHTML = "";
            if (!state.enrollments.length) {
                list.innerHTML = "<div class='stack-item'><h4>No enrollment codes</h4><p>Generate a code to enroll a new managed device.</p></div>";
                return;
            }
            state.enrollments.forEach(function (entry) {
                var item = document.createElement("div");
                item.className = "stack-item";
                item.innerHTML =
                    "<h4>" + entry.code + "</h4>" +
                    "<p>Status: " + normalizeEnrollmentStatus(entry) + "</p>" +
                    "<p>Created: " + formatTime(entry.createdAt) + "</p>";
                list.appendChild(item);
            });
        });
    }

    function renderAlerts() {
        var alerts = document.getElementById("overviewAlerts");
        alerts.innerHTML = "";
        state.children.filter(function (child) {
            return !isChildCompliant(child);
        }).forEach(function (child) {
            var item = document.createElement("div");
            item.className = "stack-item";
            item.innerHTML =
                "<h4>" + (child.name || "Device") + "</h4>" +
                "<p>Compliance needs attention. Last sync " + formatTime(child.lastSyncAt || (child.deviceInfo || {}).lastSyncAt) + ".</p>";
            alerts.appendChild(item);
        });
        if (!alerts.children.length) {
            alerts.innerHTML = "<div class='stack-item'><h4>All clear</h4><p>No compliance alerts at the moment.</p></div>";
        }
    }

    function renderChildren() {
        var container = document.getElementById("childrenGrid");
        container.innerHTML = "";
        if (!state.children.length) {
            container.innerHTML = "<div class='stack-item'><h4>No devices found</h4><p>Enroll a device first.</p></div>";
            return;
        }
        state.children.forEach(function (child) {
            var node = childCardTemplate.content.cloneNode(true);
            var deviceInfo = child.deviceInfo || {};
            var enrollmentStatus = child.enrollmentStatus || {};
            var policy = child.policy || {};
            var location = child.location || {};
            var controlMode = formatControlMode(deviceInfo.policyControlMode);
            var fleetMode = getFleetModeLabel(child);
            node.querySelector(".child-name").textContent = child.name || "Device";
            node.querySelector(".device-model").textContent = deviceInfo.model || "Unknown device";
            node.querySelector(".battery").textContent = deviceInfo.batteryLevel >= 0 ? deviceInfo.batteryLevel + "%" : "N/A";
            node.querySelector(".last-sync").textContent = formatTime(deviceInfo.lastSyncAt || child.lastSyncAt);
            node.querySelector(".location-status").textContent = formatLocationSummary(location, deviceInfo.gpsEnabled);
            var badge = node.querySelector(".compliance-badge");
            var compliant = isChildCompliant(child);
            var fullControl = !!deviceInfo.deviceOwnerEnabled;
            badge.textContent = fullControl ? "Full Control Ready" : (compliant ? "Admin Mode" : "Needs Attention");
            badge.className = "badge compliance-badge " + ((fullControl || compliant) ? "success" : "warning");
            var policyHost = node.querySelector(".child-policies");
            [
                fleetMode,
                "Control mode " + controlMode,
                policy.deviceLocked ? "Device locked" : "Device unlocked",
                policy.blockedSettings ? "Settings blocked" : "Settings open",
                policy.blockedPlayStore ? "Play Store blocked" : "Play Store open",
                policy.blockedCamera ? "Camera blocked" : "Camera open",
                policy.blockedPackageInstaller ? "Installs blocked" : "Installs open",
                policy.kioskModeEnabled ? "Kiosk enabled" : "Kiosk off",
                policy.statusBarDisabled ? "Status bar disabled" : "Status bar open",
                policy.keyguardDisabled ? "Lock screen disabled" : "Lock screen normal",
                policy.allowedAppPackages && policy.allowedAppPackages.length ? ("Kiosk apps " + policy.allowedAppPackages.length) : "Kiosk apps not set",
                "Daily limit " + (policy.dailyLimitMinutes || 0) + " min",
                policy.geoFenceEnabled ? "Geo-fence " + (policy.geoFenceRadius || 0) + "m" : "Geo-fence off",
                enrollmentStatus.completed ? "Enrollment complete" : "Enrollment pending",
                deviceInfo.deviceOwnerEnabled ? "Device owner active" : "Device owner not active"
            ].forEach(function (label) {
                var chip = document.createElement("span");
                chip.className = "policy-chip";
                chip.textContent = label;
                policyHost.appendChild(chip);
            });
            container.appendChild(node);
        });
    }

    function renderDeviceDetails() {
        var list = document.getElementById("detailsDeviceList");
        var name = document.getElementById("detailsDeviceName");
        var summary = document.getElementById("detailsDeviceSummary");
        var compliance = document.getElementById("detailsCompliancePanel");
        list.innerHTML = "";
        state.children.forEach(function (child) {
            var button = document.createElement("button");
            button.type = "button";
            button.className = child.uid === state.selectedChildUid ? "active" : "";
            button.innerHTML = "<strong>" + (child.name || "Device") + "</strong><br><span>" + (((child.deviceInfo || {}).model) || "Unknown device") + "</span>";
            button.addEventListener("click", function () {
                state.selectedChildUid = child.uid;
                render();
            });
            list.appendChild(button);
        });
        var child = getSelectedChild();
        if (!child) {
            name.textContent = "Select a device";
            summary.innerHTML = "<div class='summary-item'>No device selected.</div>";
            compliance.innerHTML = "";
            return;
        }
        var deviceInfo = child.deviceInfo || {};
        var enrollmentStatus = child.enrollmentStatus || {};
        name.textContent = child.name || "Device";
        summary.innerHTML =
            "<div class='summary-item'><strong>Fleet Mode</strong><span>" + getFleetModeLabel(child) + "</span></div>" +
            "<div class='summary-item'><strong>Manufacturer</strong><span>" + (deviceInfo.manufacturer || "N/A") + "</span></div>" +
            "<div class='summary-item'><strong>Brand</strong><span>" + (deviceInfo.brand || "N/A") + "</span></div>" +
            "<div class='summary-item'><strong>Model</strong><span>" + (deviceInfo.model || "N/A") + "</span></div>" +
            "<div class='summary-item'><strong>Android</strong><span>" + (deviceInfo.androidVersion || "N/A") + "</span></div>" +
            "<div class='summary-item'><strong>SDK</strong><span>" + (deviceInfo.sdkInt || "N/A") + "</span></div>" +
            "<div class='summary-item'><strong>Battery</strong><span>" + (deviceInfo.batteryLevel >= 0 ? deviceInfo.batteryLevel + "%" : "N/A") + "</span></div>" +
            "<div class='summary-item'><strong>Charging</strong><span>" + (deviceInfo.charging ? "Yes" : "No") + "</span></div>" +
            "<div class='summary-item'><strong>GPS</strong><span>" + (deviceInfo.gpsEnabled ? "Enabled" : "Off") + "</span></div>" +
            "<div class='summary-item'><strong>Network</strong><span>" + (deviceInfo.networkConnected ? "Connected" : "Offline") + "</span></div>" +
            "<div class='summary-item'><strong>Admin</strong><span>" + (deviceInfo.deviceAdminEnabled ? "Enabled" : "Disabled") + "</span></div>" +
            "<div class='summary-item'><strong>Device Owner</strong><span>" + (deviceInfo.deviceOwnerEnabled ? "Enabled" : "Disabled") + "</span></div>" +
            "<div class='summary-item'><strong>Control Mode</strong><span>" + formatControlMode(deviceInfo.policyControlMode) + "</span></div>" +
            "<div class='summary-item'><strong>Free Storage</strong><span>" + formatBytes(deviceInfo.storageFreeBytes) + "</span></div>" +
            "<div class='summary-item'><strong>Total Storage</strong><span>" + formatBytes(deviceInfo.storageTotalBytes) + "</span></div>" +
            "<div class='summary-item'><strong>Last Sync</strong><span>" + formatTime(deviceInfo.lastSyncAt || child.lastSyncAt) + "</span></div>";
        compliance.innerHTML =
            "<div class='stack-item'><h4>Enrollment status</h4><p>Completed: " + yesNo(enrollmentStatus.completed) + "<br>Location: " + yesNo(enrollmentStatus.locationGranted) + "<br>Usage access: " + yesNo(enrollmentStatus.usageAccessGranted) + "<br>Overlay: " + yesNo(enrollmentStatus.overlayGranted) + "<br>Device admin: " + yesNo(enrollmentStatus.deviceAdminEnabled) + "<br>Device owner: " + yesNo(enrollmentStatus.deviceOwnerEnabled) + "<br>Notification access: " + yesNo(enrollmentStatus.notificationsGranted) + "</p></div>";
    }

    function renderPolicyList() {
        var list = document.getElementById("policyChildList");
        list.innerHTML = "";
        state.children.forEach(function (child) {
            var button = document.createElement("button");
            button.type = "button";
            button.className = child.uid === state.selectedChildUid ? "active" : "";
            button.innerHTML = "<strong>" + (child.name || "Device") + "</strong><br><span>" + (((child.deviceInfo || {}).model) || "Unknown device") + "</span>";
            button.addEventListener("click", function () {
                state.selectedChildUid = child.uid;
                render();
            });
            list.appendChild(button);
        });
    }

    function renderOverviewDeviceList() {
        var list = document.getElementById("overviewDeviceList");
        list.innerHTML = "";
        state.children.forEach(function (child) {
            var button = document.createElement("button");
            button.type = "button";
            button.className = child.uid === state.selectedChildUid ? "active" : "";
            button.innerHTML = "<strong>" + (child.name || "Device") + "</strong><br><span>" + (((child.deviceInfo || {}).model) || "Unknown device") + "</span>";
            button.addEventListener("click", function () {
                state.selectedChildUid = child.uid;
                render();
            });
            list.appendChild(button);
        });
    }

    function renderOverviewDeviceSummary() {
        var child = getSelectedChild();
        var title = document.getElementById("overviewDeviceName");
        var summary = document.getElementById("overviewDeviceSummary");
        var locationPanel = document.getElementById("overviewLocationPanel");
        var historyPanel = document.getElementById("overviewLocationHistory");
        var preview = document.getElementById("overviewNotificationPreview");
        if (!child) {
            title.textContent = "Select a device";
            summary.innerHTML = "<div class='summary-item'>No device selected.</div>";
            locationPanel.innerHTML = "";
            historyPanel.innerHTML = "";
            preview.innerHTML = "";
            return;
        }
        var deviceInfo = child.deviceInfo || {};
        var policy = child.policy || {};
        var location = child.location || {};
        title.textContent = child.name || "Device";
        summary.innerHTML =
            "<div class='summary-item'><strong>Fleet Mode</strong><span>" + getFleetModeLabel(child) + "</span></div>" +
            "<div class='summary-item'><strong>Model</strong><span>" + (deviceInfo.model || "Unknown device") + "</span></div>" +
            "<div class='summary-item'><strong>Last Sync</strong><span>" + formatTime(deviceInfo.lastSyncAt || child.lastSyncAt) + "</span></div>" +
            "<div class='summary-item'><strong>Battery</strong><span>" + (deviceInfo.batteryLevel >= 0 ? deviceInfo.batteryLevel + "%" : "N/A") + "</span></div>" +
            "<div class='summary-item'><strong>Status</strong><span>" + (isChildCompliant(child) ? "Compliant" : "Needs attention") + "</span></div>" +
            "<div class='summary-item'><strong>Control Mode</strong><span>" + formatControlMode(deviceInfo.policyControlMode) + "</span></div>" +
            "<div class='summary-item'><strong>Lock</strong><span>" + (policy.deviceLocked ? "Enabled" : "Disabled") + "</span></div>" +
            "<div class='summary-item'><strong>Play Store</strong><span>" + (policy.blockedPlayStore ? "Blocked" : "Open") + "</span></div>" +
            "<div class='summary-item'><strong>Kiosk</strong><span>" + (policy.kioskModeEnabled ? "Enabled" : "Disabled") + "</span></div>" +
            "<div class='summary-item'><strong>Status Bar</strong><span>" + (policy.statusBarDisabled ? "Disabled" : "Enabled") + "</span></div>";
        renderLocationPanel(locationPanel, location, deviceInfo.gpsEnabled);
        renderLocationHistoryPanel(historyPanel, child.locationHistory || {});
        renderNotificationPreview(child.uid, preview);
    }

    function renderPolicyEditor() {
        var child = getSelectedChild();
        if (!child) {
            document.getElementById("policyEditorName").textContent = "Select a device";
            document.getElementById("policyCapabilityNote").textContent = "";
            policyAppSearchInput.disabled = true;
            policyProfileNameInput.disabled = true;
            savePolicyProfileButton.disabled = true;
            applyPolicyProfileButton.disabled = true;
            return;
        }
        var policy = child.policy || {};
        document.getElementById("policyEditorName").textContent = "Restrict apps on " + (child.name || "Device");
        document.getElementById("policyCapabilityNote").textContent = "Turn on restriction for installed apps, or enable allow-only mode so only selected apps can be opened on the device.";
        policyAllowOnlyModeInput.checked = !!policy.allowOnlyListedApps;
        document.getElementById("policyLockDevice").checked = !!policy.deviceLocked;
        document.getElementById("policyBlockSettings").checked = !!policy.blockedSettings;
        document.getElementById("policyBlockPlayStore").checked = !!policy.blockedPlayStore;
        document.getElementById("policyBlockCamera").checked = !!policy.blockedCamera;
        document.getElementById("policyBlockInstalls").checked = !!policy.blockedPackageInstaller;
        document.getElementById("policyKioskMode").checked = !!policy.kioskModeEnabled;
        document.getElementById("policyDisableStatusBar").checked = !!policy.statusBarDisabled;
        document.getElementById("policyDisableKeyguard").checked = !!policy.keyguardDisabled;
        document.getElementById("policyScreenMinutes").value = policy.dailyLimitMinutes || 0;
        document.getElementById("policyGeoFenceRadius").value = policy.geoFenceRadius || 0;
        policyAppSearchInput.disabled = false;
        policyProfileNameInput.disabled = false;
        savePolicyProfileButton.disabled = false;
        applyPolicyProfileButton.disabled = !state.selectedPolicyProfileId;
        if (state.selectedPolicyProfileId) {
            var activeProfile = getSelectedPolicyProfile();
            policyProfileNameInput.value = activeProfile ? (activeProfile.name || "") : "";
        }
    }

    function renderAppList() {
        var child = getSelectedChild();
        var host = document.getElementById("portalAppList");
        host.innerHTML = "";
        if (!child || !child.apps || !child.apps.length) {
            host.innerHTML = "<div class='stack-item'><h4>No apps synced</h4><p>Open the managed device once and let app sync complete.</p></div>";
            return;
        }
        var searchText = (policyAppSearchInput.value || "").trim().toLowerCase();
        var allowOnlyMode = !!((child.policy || {}).allowOnlyListedApps);
        child.apps.map(function (app, index) {
            return { app: app, index: index };
        }).sort(function (a, b) {
            return ((a.app.appName || "")).localeCompare(b.app.appName || "");
        }).filter(function (entry) {
            if (!searchText) {
                return true;
            }
            var appName = (entry.app.appName || "").toLowerCase();
            var packageName = (entry.app.packageName || "").toLowerCase();
            return appName.indexOf(searchText) >= 0 || packageName.indexOf(searchText) >= 0;
        }).forEach(function (entry) {
            var app = entry.app;
            var row = document.createElement("label");
            row.className = "toggle-row";
            row.setAttribute("data-package-name", app.packageName || "");
            var title = document.createElement("span");
            title.textContent = (app.appName || app.packageName || "App") + " (" + (app.packageName || "") + ")";
            var controls = document.createElement("div");
            var blockCheckbox = document.createElement("input");
            blockCheckbox.type = "checkbox";
            blockCheckbox.checked = !!app.blocked;
            blockCheckbox.title = "Restrict app";
            blockCheckbox.className = "app-block-checkbox";
            blockCheckbox.addEventListener("change", function () {
                togglePortalAppBlock(child.uid, entry.index, app, blockCheckbox.checked);
            });
            var allowCheckbox = document.createElement("input");
            allowCheckbox.type = "checkbox";
            allowCheckbox.checked = !!isAppAllowedInKiosk(child, app);
            allowCheckbox.title = "Allow app";
            allowCheckbox.className = "app-kiosk-checkbox";
            allowCheckbox.addEventListener("change", function () {
                toggleAllowedKioskApp(child.uid, child, app, allowCheckbox.checked);
            });
            var statusLabel = document.createElement("span");
            statusLabel.className = "app-status-label";
            statusLabel.textContent = allowOnlyMode
                ? (allowCheckbox.checked ? "Allowed" : "Auto-blocked")
                : (blockCheckbox.checked ? "Restricted" : "Allowed");
            row.appendChild(title);
            if (allowOnlyMode) {
                controls.appendChild(allowCheckbox);
            } else {
                controls.appendChild(blockCheckbox);
            }
            controls.appendChild(statusLabel);
            row.appendChild(controls);
            host.appendChild(row);
        });
        if (!host.children.length) {
            host.innerHTML = "<div class='stack-item'><h4>No matching apps</h4><p>Try a different app name or package search.</p></div>";
        }
    }

    function renderBlockedAppsSummary() {
        var child = getSelectedChild();
        var host = document.getElementById("blockedAppsSummary");
        host.innerHTML = "";
        if (!child) {
            return;
        }
        var blockedApps = (child.apps || []).filter(function (app) {
            return !!app.blocked;
        });
        var allowedApps = (child.apps || []).filter(function (app) {
            return isAppAllowedInKiosk(child, app);
        });
        var allowOnlyMode = !!((child.policy || {}).allowOnlyListedApps);
        var item = document.createElement("div");
        item.className = "stack-item";
        item.innerHTML =
            "<h4>" + (allowOnlyMode ? "Allow-only mode active" : "Currently restricted apps") + "</h4>" +
            "<p>" + (allowOnlyMode
                ? (allowedApps.length
                    ? "Only these apps are allowed: " + allowedApps.map(function (app) { return app.appName || app.packageName; }).slice(0, 12).join(", ")
                    : "No apps are allowed yet. Select at least one app as Allowed or the user will be blocked from opening managed apps.")
                : (blockedApps.length
                    ? blockedApps.map(function (app) { return app.appName || app.packageName; }).slice(0, 12).join(", ")
                    : "No restricted apps yet. Search Facebook, YouTube, Instagram, or any installed app below and enable restriction.")) + "</p>";
        host.appendChild(item);
    }

    function togglePortalAppBlock(childUid, index, app, blocked) {
        var child = state.children.find(function (entry) {
            return entry.uid === childUid;
        });
        var policy = child && child.policy ? child.policy : {};
        var blockedPackages = (policy.blockedAppPackages || []).slice();
        var packageIndex = blockedPackages.indexOf(app.packageName);
        if (blocked && packageIndex < 0) {
            blockedPackages.push(app.packageName);
        }
        if (!blocked && packageIndex >= 0) {
            blockedPackages.splice(packageIndex, 1);
        }
        db.ref("users/childs/" + childUid).update({
            ["apps/" + index + "/blocked"]: blocked,
            ["policy/blockedAppPackages"]: blockedPackages,
            ["policy/updatedAt"]: Date.now()
        })
            .then(function () {
                return writeAuditLog("app_block_updated", childUid, (app.appName || app.packageName || "App") + "=" + blocked);
            })
            .then(function () {
                setPortalMessage("App policy updated.");
            })
            .catch(handleError);
    }

    function applyAppPreset(presetName) {
        var child = getSelectedChild();
        if (!child || !child.apps || !child.apps.length) {
            setPortalMessage("Select a device with synced apps first.");
            return;
        }
        var updates = {};
        var allowedPackages = [];
        var blockedPackages = [];
        var allowOnlyMode = false;
        var workMatchers = [
            "lgd", "mobile safe", "outlook", "gmail", "teams", "zoom", "meet",
            "chrome", "edge", "drive", "docs", "sheets", "word", "excel", "powerpoint",
            "onedrive", "slack", "webex", "authenticator"
        ];
        var lgdOfficeMatchers = [
            "lgd", "mobile safe", "chrome", "edge", "teams", "outlook", "gmail",
            "authenticator", "onedrive", "drive"
        ];
        var socialMatchers = [
            "facebook", "instagram", "youtube", "x", "twitter", "snapchat",
            "tiktok", "telegram", "whatsapp", "messenger", "netflix", "mx player"
        ];

        if (presetName === "lgd_office_only") {
            allowOnlyMode = true;
            child.apps.forEach(function (app, index) {
                var isAllowed = appMatchesAny(app, lgdOfficeMatchers) || app.packageName === "com.mansourappdevelopment.androidapp.kidsafe";
                updates["apps/" + index + "/blocked"] = !isAllowed;
                if (isAllowed) {
                    allowedPackages.push(app.packageName);
                }
            });
        } else if (presetName === "work_essentials") {
            allowOnlyMode = true;
            child.apps.forEach(function (app, index) {
                var isAllowed = appMatchesAny(app, workMatchers) || app.packageName === "com.mansourappdevelopment.androidapp.kidsafe";
                updates["apps/" + index + "/blocked"] = !isAllowed;
                if (isAllowed) {
                    allowedPackages.push(app.packageName);
                }
            });
        } else if (presetName === "block_social") {
            child.apps.forEach(function (app, index) {
                var isBlocked = appMatchesAny(app, socialMatchers);
                updates["apps/" + index + "/blocked"] = isBlocked;
                if (isBlocked) {
                    blockedPackages.push(app.packageName);
                }
            });
        } else if (presetName === "allow_all") {
            child.apps.forEach(function (app, index) {
                updates["apps/" + index + "/blocked"] = false;
                allowedPackages.push(app.packageName);
            });
        } else if (presetName === "clear_all") {
            child.apps.forEach(function (app, index) {
                updates["apps/" + index + "/blocked"] = false;
            });
        }

        updates["policy/allowOnlyListedApps"] = allowOnlyMode;
        updates["policy/allowedAppPackages"] = allowedPackages;
        updates["policy/blockedAppPackages"] = blockedPackages;
        updates["policy/updatedAt"] = Date.now();

        db.ref("users/childs/" + child.uid).update(updates)
            .then(function () {
                return writeAuditLog("app_preset_applied", child.uid, presetName);
            })
            .then(function () {
                if (presetName === "lgd_office_only") {
                    setPortalMessage("LGD Office Only preset applied. Only LGD office apps will run.");
                } else if (presetName === "work_essentials") {
                    setPortalMessage("Work Essentials preset applied. Only selected work apps will run.");
                } else if (presetName === "block_social") {
                    setPortalMessage("Social apps preset applied.");
                } else if (presetName === "allow_all") {
                    setPortalMessage("All apps are now allowed.");
                } else {
                    setPortalMessage("All app restrictions cleared.");
                }
            })
            .catch(handleError);
    }

    function appMatchesAny(app, matchers) {
        var appName = ((app && app.appName) || "").toLowerCase();
        var packageName = ((app && app.packageName) || "").toLowerCase();
        return matchers.some(function (matcher) {
            return appName.indexOf(matcher) >= 0 || packageName.indexOf(matcher) >= 0;
        });
    }

    function renderPolicyProfiles() {
        var list = document.getElementById("policyProfilesList");
        list.innerHTML = "";
        if (!state.policyProfiles.length) {
            list.innerHTML = "<div class='stack-item'><h4>No saved profiles</h4><p>Use the current policy form to save reusable device policies.</p></div>";
            return;
        }
        state.policyProfiles.forEach(function (profile) {
            var item = document.createElement("div");
            item.className = "stack-item policy-profile-item" + (profile.id === state.selectedPolicyProfileId ? " selected" : "");
            var tags = [];
            var definition = profile.definition || {};
            tags.push(definition.allowOnlyListedApps ? "Allow-only" : "Block-list");
            tags.push(definition.deviceLocked ? "Lock" : "Unlock");
            tags.push(definition.blockedSettings ? "Settings blocked" : "Settings open");
            tags.push(definition.blockedPlayStore ? "Play Store blocked" : "Play Store open");
            tags.push(definition.kioskModeEnabled ? "Kiosk" : "Standard");
            tags.push("Apps " + (((definition.allowOnlyListedApps ? definition.allowedAppPackages : definition.blockedAppPackages) || []).length || 0));
            item.innerHTML =
                "<h4>" + (profile.name || "Policy profile") + "</h4>" +
                "<p>Updated: " + formatTime(profile.updatedAt || profile.createdAt) + "<br>" + tags.join(" • ") + "</p>";
            var actions = document.createElement("div");
            actions.className = "form-actions compact-actions";

            var loadButton = document.createElement("button");
            loadButton.type = "button";
            loadButton.className = "ghost-button";
            loadButton.textContent = "Load";
            loadButton.addEventListener("click", function () {
                state.selectedPolicyProfileId = profile.id;
                loadPolicyProfileIntoEditor(profile);
                setPortalMessage("Profile loaded into the policy editor.");
                renderPolicyProfiles();
            });

            var applyButton = document.createElement("button");
            applyButton.type = "button";
            applyButton.className = "primary-button";
            applyButton.textContent = "Apply";
            applyButton.addEventListener("click", function () {
                state.selectedPolicyProfileId = profile.id;
                applyPolicyProfile(profile);
            });

            var deleteButton = document.createElement("button");
            deleteButton.type = "button";
            deleteButton.className = "ghost-button danger-button";
            deleteButton.textContent = "Delete";
            deleteButton.addEventListener("click", function () {
                deletePolicyProfile(profile);
            });

            actions.appendChild(loadButton);
            actions.appendChild(applyButton);
            actions.appendChild(deleteButton);
            item.appendChild(actions);
            list.appendChild(item);
        });
    }

    function renderNotifications() {
        var feed = document.getElementById("notificationsFeed");
        feed.innerHTML = "";
        if (!state.notifications.length) {
            feed.innerHTML = "<div class='timeline-item'><h4>No notifications captured</h4><p>Enable notification access on the managed device to mirror alerts here.</p><strong>Waiting for data</strong></div>";
            return;
        }
        state.notifications.forEach(function (entry) {
            var item = document.createElement("div");
            item.className = "timeline-item";
            item.innerHTML =
                "<h4>" + (entry.title || entry.packageName || "Notification") + "</h4>" +
                "<p>" + (entry.text || entry.packageName || "") + "</p>" +
                "<strong>" + (entry.childName || "Device") + " • " + formatTime(entry.postedAt) + "</strong>";
            feed.appendChild(item);
        });
    }

    function renderCommandList() {
        var list = document.getElementById("commandChildList");
        var heading = document.getElementById("commandEditorName");
        var note = document.getElementById("commandCapabilityNote");
        list.innerHTML = "";
        var child = getSelectedChild();
        heading.textContent = child ? ("Commands for " + (child.name || "Device")) : "Select a device";
        note.textContent = child
            ? (supportsDeviceOwnerControls(child)
                ? "Full managed commands are available."
                : "Only basic commands are reliable on this device. Kiosk commands need Device Owner mode.")
            : "";
        state.children.forEach(function (entry) {
            var button = document.createElement("button");
            button.type = "button";
            button.className = entry.uid === state.selectedChildUid ? "active" : "";
            button.innerHTML = "<strong>" + (entry.name || "Device") + "</strong><br><span>" + (((entry.deviceInfo || {}).model) || "Unknown device") + "</span>";
            button.addEventListener("click", function () {
                state.selectedChildUid = entry.uid;
                render();
            });
            list.appendChild(button);
        });
        updateCommandButtonState(child);
    }

    function renderCommandTimeline() {
        var timeline = document.getElementById("commandTimeline");
        timeline.innerHTML = "";
        var child = getSelectedChild();
        if (!child) {
            timeline.innerHTML = "<div class='timeline-item'><h4>No device selected</h4><p>Select a device to view command history.</p><strong>Waiting</strong></div>";
            return;
        }
        var commands = state.commands.filter(function (entry) {
            return entry.childUid === child.uid;
        }).slice(0, 20);
        if (!commands.length) {
            timeline.innerHTML = "<div class='timeline-item'><h4>No commands yet</h4><p>Use the buttons above to push device actions.</p><strong>Idle</strong></div>";
            return;
        }
        commands.forEach(function (entry) {
            var item = document.createElement("div");
            item.className = "timeline-item";
            item.innerHTML =
                "<h4>" + prettifyAction(entry.action) + "</h4>" +
                "<p>Status: " + (entry.status || "pending") + (entry.result ? (" • " + entry.result) : "") + "</p>" +
                "<strong>" + formatTime(entry.createdAt) + "</strong>";
            timeline.appendChild(item);
        });
    }

    function enqueueCommand(action) {
        var child = getSelectedChild();
        if (!child) {
            setPortalMessage("Select a device first.");
            return;
        }
        if (!supportsCommand(child, action)) {
            setPortalMessage("This command needs a full-managed Device Owner device.");
            return;
        }
        var commandRef = db.ref("users/childs/" + child.uid + "/commands").push();
        commandRef.set({
            action: action,
            actorUid: state.parentUid,
            parentUid: state.parentUid,
            createdAt: Date.now(),
            status: "pending"
        }).then(function () {
            return writeAuditLog("command_enqueued", child.uid, action);
        }).then(function () {
            setPortalMessage("Command queued: " + prettifyAction(action));
        }).catch(handleError);
    }

    function isAppAllowedInKiosk(child, app) {
        var policy = child.policy || {};
        var allowed = policy.allowedAppPackages || [];
        return allowed.indexOf(app.packageName) >= 0;
    }

    function getAllowedKioskPackages(child) {
        var policy = child.policy || {};
        return (policy.allowedAppPackages || []).slice();
    }

    function toggleAllowedKioskApp(childUid, child, app, allowed) {
        var packages = getAllowedKioskPackages(child);
        var index = packages.indexOf(app.packageName);
        if (allowed && index < 0) {
            packages.push(app.packageName);
        }
        if (!allowed && index >= 0) {
            packages.splice(index, 1);
        }
        var appIndex = findAppIndex(child, app.packageName);
        var updates = {
            ["policy/allowedAppPackages"]: packages,
            ["policy/updatedAt"]: Date.now()
        };
        var allowOnlyMode = !!((child.policy || {}).allowOnlyListedApps);
        if (appIndex >= 0) {
            updates["apps/" + appIndex + "/blocked"] = allowOnlyMode ? !allowed : !!app.blocked;
        }
        db.ref("users/childs/" + childUid).update(updates)
            .then(function () {
                return writeAuditLog("allowed_app_list_updated", childUid, app.packageName + "=" + allowed);
            })
            .then(function () {
                setPortalMessage(allowOnlyMode ? "Allowed app list updated." : "App allow list updated.");
            })
            .catch(handleError);
    }

    function findAppIndex(child, packageName) {
        var apps = child && child.apps ? child.apps : [];
        for (var i = 0; i < apps.length; i += 1) {
            if ((apps[i] || {}).packageName === packageName) {
                return i;
            }
        }
        return -1;
    }

    function renderNotificationPreview(childUid, host) {
        host.innerHTML = "";
        var childNotifications = state.notifications.filter(function (entry) {
            return entry.childUid === childUid;
        }).slice(0, 3);
        if (!childNotifications.length) {
            host.innerHTML = "<div class='stack-item'><h4>No notification preview</h4><p>Grant notification access on the device to mirror alerts.</p></div>";
            return;
        }
        childNotifications.forEach(function (entry) {
            var item = document.createElement("div");
            item.className = "stack-item";
            item.innerHTML =
                "<h4>" + (entry.title || entry.packageName || "Notification") + "</h4>" +
                "<p>" + (entry.text || "") + "</p>";
            host.appendChild(item);
        });
    }

    function detachSelectedDevice() {
        var child = getSelectedChild();
        if (!child) {
            setPortalMessage("Select a device first.");
            return;
        }
        if (!window.confirm("Detach " + (child.name || "this device") + " from this administrator?")) {
            return;
        }
        db.ref("users/childs/" + child.uid).update({
            parentUid: "",
            parentEmail: "",
            lastDetachedAt: Date.now()
        }).then(function () {
            return writeAuditLog("device_detached", child.uid, child.name || child.uid);
        }).then(function () {
            state.selectedChildUid = null;
            setPortalMessage("Device detached.");
        }).catch(handleError);
    }

    function deleteSelectedDevice() {
        var child = getSelectedChild();
        if (!child) {
            setPortalMessage("Select a device first.");
            return;
        }
        if (!window.confirm("Delete " + (child.name || "this device") + " permanently from Firebase?")) {
            return;
        }
        db.ref("users/childs/" + child.uid).remove()
            .then(function () {
                return cleanupEnrollmentsForDevice(child.uid);
            })
            .then(function () {
                return writeAuditLog("device_deleted", child.uid, child.name || child.uid);
            })
            .then(function () {
                state.selectedChildUid = null;
                setPortalMessage("Device deleted.");
            })
            .catch(handleError);
    }

    function cleanupEnrollmentsForDevice(childUid) {
        return db.ref("users/enrollments").once("value").then(function (snapshot) {
            var updates = {};
            snapshot.forEach(function (entrySnapshot) {
                var entry = entrySnapshot.val() || {};
                if (entry.childUid === childUid) {
                    updates[entrySnapshot.key + "/childUid"] = null;
                    updates[entrySnapshot.key + "/childEmail"] = null;
                    updates[entrySnapshot.key + "/claimedAt"] = null;
                    updates[entrySnapshot.key + "/status"] = "deleted";
                }
            });
            if (Object.keys(updates).length) {
                return db.ref("users/enrollments").update(updates);
            }
        });
    }

    function getCurrentPolicyDefinition() {
        var child = getSelectedChild();
        var blockedPackages = getBlockedAppPackagesFromEditor();
        var allowedPackages = getAllowedAppPackagesFromEditor();
        return {
            deviceLocked: document.getElementById("policyLockDevice").checked,
            blockedSettings: document.getElementById("policyBlockSettings").checked,
            blockedPlayStore: document.getElementById("policyBlockPlayStore").checked,
            blockedCamera: document.getElementById("policyBlockCamera").checked,
            blockedPackageInstaller: document.getElementById("policyBlockInstalls").checked,
            allowOnlyListedApps: document.getElementById("policyAllowOnlyMode").checked,
            kioskModeEnabled: document.getElementById("policyKioskMode").checked,
            statusBarDisabled: document.getElementById("policyDisableStatusBar").checked,
            keyguardDisabled: document.getElementById("policyDisableKeyguard").checked,
            dailyLimitMinutes: Number(document.getElementById("policyScreenMinutes").value || 0),
            screenTimeEnabled: Number(document.getElementById("policyScreenMinutes").value || 0) > 0,
            geoFenceRadius: Number(document.getElementById("policyGeoFenceRadius").value || 0),
            geoFenceEnabled: Number(document.getElementById("policyGeoFenceRadius").value || 0) > 0,
            allowedAppPackages: allowedPackages,
            blockedAppPackages: blockedPackages,
            sourceDeviceUid: child ? child.uid : "",
            updatedAt: Date.now()
        };
    }

    function getBlockedAppPackagesFromEditor() {
        var blockedPackages = [];
        document.querySelectorAll("#portalAppList .toggle-row").forEach(function (row) {
            var packageName = row.getAttribute("data-package-name");
            var blockCheckbox = row.querySelector(".app-block-checkbox");
            if (packageName && blockCheckbox && blockCheckbox.checked) {
                blockedPackages.push(packageName);
            }
        });
        return blockedPackages;
    }

    function getAllowedAppPackagesFromEditor() {
        var allowedPackages = [];
        document.querySelectorAll("#portalAppList .toggle-row").forEach(function (row) {
            var packageName = row.getAttribute("data-package-name");
            var kioskCheckbox = row.querySelector(".app-kiosk-checkbox");
            if (packageName && kioskCheckbox && kioskCheckbox.checked) {
                allowedPackages.push(packageName);
            }
        });
        return allowedPackages;
    }

    function getSelectedPolicyProfile() {
        return state.policyProfiles.find(function (profile) {
            return profile.id === state.selectedPolicyProfileId;
        });
    }

    function clearPolicyProfileSelection() {
        state.selectedPolicyProfileId = null;
        policyProfileNameInput.value = "";
        applyPolicyProfileButton.disabled = true;
        renderPolicyProfiles();
    }

    function savePolicyProfile() {
        var child = getSelectedChild();
        if (!child) {
            setPortalMessage("Select a device first.");
            return;
        }
        var profileName = policyProfileNameInput.value.trim();
        if (!profileName) {
            setPortalMessage("Enter a policy profile name first.");
            return;
        }
        var definition = getCurrentPolicyDefinition();
        var profileId = state.selectedPolicyProfileId;
        var profileRef = profileId
            ? db.ref("users/parents/" + state.parentUid + "/policyProfiles/" + profileId)
            : db.ref("users/parents/" + state.parentUid + "/policyProfiles").push();
        var payload = {
            name: profileName,
            definition: definition,
            updatedAt: Date.now(),
            createdAt: profileId ? (getSelectedPolicyProfile() || {}).createdAt || Date.now() : Date.now()
        };
        profileRef.set(payload)
            .then(function () {
                state.selectedPolicyProfileId = profileRef.key;
                return writeAuditLog("policy_profile_saved", child.uid, profileName);
            })
            .then(function () {
                setPortalMessage("Policy profile saved.");
            })
            .catch(handleError);
    }

    function loadPolicyProfileIntoEditor(profile) {
        if (!profile || !profile.definition) {
            return;
        }
        var definition = profile.definition;
        policyProfileNameInput.value = profile.name || "";
        document.getElementById("policyLockDevice").checked = !!definition.deviceLocked;
        document.getElementById("policyBlockSettings").checked = !!definition.blockedSettings;
        document.getElementById("policyBlockPlayStore").checked = !!definition.blockedPlayStore;
        document.getElementById("policyBlockCamera").checked = !!definition.blockedCamera;
        document.getElementById("policyBlockInstalls").checked = !!definition.blockedPackageInstaller;
        document.getElementById("policyAllowOnlyMode").checked = !!definition.allowOnlyListedApps;
        document.getElementById("policyKioskMode").checked = !!definition.kioskModeEnabled;
        document.getElementById("policyDisableStatusBar").checked = !!definition.statusBarDisabled;
        document.getElementById("policyDisableKeyguard").checked = !!definition.keyguardDisabled;
        document.getElementById("policyScreenMinutes").value = definition.dailyLimitMinutes || 0;
        document.getElementById("policyGeoFenceRadius").value = definition.geoFenceRadius || 0;
        document.querySelectorAll("#portalAppList .toggle-row").forEach(function (row) {
            var packageName = row.getAttribute("data-package-name");
            var blockCheckbox = row.querySelector(".app-block-checkbox");
            var kioskCheckbox = row.querySelector(".app-kiosk-checkbox");
            if (blockCheckbox) {
                blockCheckbox.checked = (definition.blockedAppPackages || []).indexOf(packageName) >= 0;
            }
            if (kioskCheckbox) {
                kioskCheckbox.checked = (definition.allowedAppPackages || []).indexOf(packageName) >= 0;
            }
        });
        applyPolicyProfileButton.disabled = false;
    }

    function applySelectedPolicyProfile() {
        var profile = getSelectedPolicyProfile();
        if (!profile) {
            setPortalMessage("Select a saved profile first.");
            return;
        }
        applyPolicyProfile(profile);
    }

    function applyPolicyProfile(profile) {
        var child = getSelectedChild();
        if (!child) {
            setPortalMessage("Select a device first.");
            return;
        }
        if (!profile || !profile.definition) {
            setPortalMessage("Select a valid policy profile first.");
            return;
        }
        var definition = profile.definition;
        var updates = buildPolicyUpdatesFromDefinition(definition);
        var childRoot = db.ref("users/childs/" + child.uid);
        childRoot.child("policy").update(updates)
            .then(function () {
                return syncAppsFromPolicyProfile(child, definition);
            })
            .then(function () {
                return syncScreenTimeNode(child.uid, definition.dailyLimitMinutes || 0);
            })
            .then(function () {
                return writeAuditLog("policy_profile_applied", child.uid, profile.name || profile.id);
            })
            .then(function () {
                state.selectedPolicyProfileId = profile.id;
                loadPolicyProfileIntoEditor(profile);
                setPortalMessage("Policy profile applied to " + (child.name || "device") + ".");
            })
            .catch(handleError);
    }

    function buildPolicyUpdatesFromDefinition(definition) {
        return {
            deviceLocked: !!definition.deviceLocked,
            blockedSettings: !!definition.blockedSettings,
            blockedPlayStore: !!definition.blockedPlayStore,
            blockedCamera: !!definition.blockedCamera,
            blockedPackageInstaller: !!definition.blockedPackageInstaller,
            allowOnlyListedApps: !!definition.allowOnlyListedApps,
            kioskModeEnabled: !!definition.kioskModeEnabled,
            statusBarDisabled: !!definition.statusBarDisabled,
            keyguardDisabled: !!definition.keyguardDisabled,
            allowedAppPackages: (definition.allowedAppPackages || []).slice(),
            blockedAppPackages: (definition.blockedAppPackages || []).slice(),
            screenTimeEnabled: !!definition.screenTimeEnabled,
            dailyLimitMinutes: Number(definition.dailyLimitMinutes || 0),
            geoFenceRadius: Number(definition.geoFenceRadius || 0),
            geoFenceEnabled: !!definition.geoFenceEnabled,
            updatedAt: Date.now()
        };
    }

    function syncAppsFromPolicyProfile(child, definition) {
        if (!child.apps || !child.apps.length) {
            return Promise.resolve();
        }
        var updates = {};
        child.apps.forEach(function (app, index) {
            if (definition.allowOnlyListedApps) {
                updates[index + "/blocked"] = (definition.allowedAppPackages || []).indexOf(app.packageName) < 0;
            } else {
                updates[index + "/blocked"] = (definition.blockedAppPackages || []).indexOf(app.packageName) >= 0;
            }
        });
        return db.ref("users/childs/" + child.uid + "/apps").update(updates);
    }

    function syncScreenTimeNode(childUid, dailyMinutes) {
        if (dailyMinutes > 0) {
            var hours = Math.floor(dailyMinutes / 60);
            var minutes = dailyMinutes % 60;
            return db.ref("users/childs/" + childUid + "/screenLock").set({
                hours: hours,
                minutes: minutes,
                timeInMinutes: dailyMinutes,
                timeInSeconds: hours * 3600 + minutes * 60,
                locked: true
            });
        }
        return db.ref("users/childs/" + childUid + "/screenLock").remove();
    }

    function deletePolicyProfile(profile) {
        if (!profile) {
            return;
        }
        if (!window.confirm("Delete policy profile " + (profile.name || "this profile") + "?")) {
            return;
        }
        db.ref("users/parents/" + state.parentUid + "/policyProfiles/" + profile.id).remove()
            .then(function () {
                if (state.selectedPolicyProfileId === profile.id) {
                    clearPolicyProfileSelection();
                }
                return writeAuditLog("policy_profile_deleted", "", profile.name || profile.id);
            })
            .then(function () {
                setPortalMessage("Policy profile deleted.");
            })
            .catch(handleError);
    }

    function renderAuditTimeline() {
        var timeline = document.getElementById("auditTimeline");
        timeline.innerHTML = "";
        if (!state.auditLogs.length) {
            timeline.innerHTML = "<div class='timeline-item'><h4>No audit logs</h4><p>Actions from Android and portal will appear here.</p><strong>Waiting for data</strong></div>";
            return;
        }
        state.auditLogs.forEach(function (entry) {
            var item = document.createElement("div");
            item.className = "timeline-item";
            item.innerHTML =
                "<h4>" + prettifyAction(entry.action) + "</h4>" +
                "<p>" + (entry.detail || "No detail") + "</p>" +
                "<strong>" + formatTime(entry.createdAt) + "</strong>";
            timeline.appendChild(item);
        });
    }

    function expirePendingCodes() {
        return db.ref("users/enrollments").once("value").then(function (snapshot) {
            var updates = {};
            snapshot.forEach(function (entrySnapshot) {
                var entry = entrySnapshot.val() || {};
                if (entry.parentUid === state.parentUid && entry.status === "pending") {
                    updates[entrySnapshot.key + "/status"] = "expired";
                }
            });
            if (Object.keys(updates).length) {
                return db.ref("users/enrollments").update(updates);
            }
        });
    }

    function writeAuditLog(action, childUid, detail) {
        var logRef = db.ref("users/auditLogs").push();
        return logRef.set({
            action: action,
            actorUid: state.parentUid,
            parentUid: state.parentUid,
            childUid: childUid || "",
            detail: detail || "",
            createdAt: Date.now()
        });
    }

    function isEnrollmentActive(entry) {
        return entry.createdAt && (Date.now() - entry.createdAt) <= 24 * 60 * 60 * 1000;
    }

    function normalizeEnrollmentStatus(entry) {
        if (entry.status === "pending" && !isEnrollmentActive(entry)) {
            return "expired";
        }
        return entry.status || "unknown";
    }

    function isChildCompliant(child) {
        var enrollmentStatus = child.enrollmentStatus || {};
        return !!enrollmentStatus.completed;
    }

    function formatControlMode(mode) {
        if (!mode) {
            return "Overlay only";
        }
        if (mode === "DEVICE_OWNER") {
            return "Device owner";
        }
        if (mode === "DEVICE_ADMIN") {
            return "Device admin";
        }
        return "Overlay only";
    }

    function getFleetModeLabel(child) {
        var deviceInfo = child.deviceInfo || {};
        return deviceInfo.deviceOwnerEnabled ? "Full Managed" : "Partial Control";
    }

    function supportsDeviceOwnerControls(child) {
        var deviceInfo = child.deviceInfo || {};
        return !!deviceInfo.deviceOwnerEnabled;
    }

    function supportsCommand(child, action) {
        if (!child) {
            return false;
        }
        if (action === "sync_now" || action === "refresh_apps" || action === "lock_now" || action === "unlock_now") {
            return true;
        }
        return supportsDeviceOwnerControls(child);
    }

    function updateCommandButtonState(child) {
        Object.keys(commandButtons).forEach(function (action) {
            commandButtons[action].disabled = !supportsCommand(child, action);
        });
    }

    function formatTime(timestamp) {
        if (!timestamp) {
            return "N/A";
        }
        try {
            return new Date(timestamp).toLocaleString();
        } catch (error) {
            return "N/A";
        }
    }

    function yesNo(value) {
        return value ? "Yes" : "No";
    }

    function formatBytes(bytes) {
        if (!bytes || bytes <= 0) {
            return "N/A";
        }
        var units = ["B", "KB", "MB", "GB", "TB"];
        var index = 0;
        var size = bytes;
        while (size >= 1024 && index < units.length - 1) {
            size = size / 1024;
            index += 1;
        }
        return size.toFixed(index === 0 ? 0 : 1) + " " + units[index];
    }

    function formatLocationSummary(location, gpsEnabled) {
        if (!gpsEnabled) {
            return "GPS off";
        }
        if (!location || typeof location.latitude !== "number" || typeof location.longitude !== "number") {
            return "Live";
        }
        return location.latitude.toFixed(5) + ", " + location.longitude.toFixed(5);
    }

    function renderLocationPanel(host, location, gpsEnabled) {
        host.innerHTML = "";
        if (!gpsEnabled) {
            host.innerHTML = "<div class='stack-item'><h4>Location unavailable</h4><p>GPS is off on the managed device.</p></div>";
            return;
        }
        if (!location || typeof location.latitude !== "number" || typeof location.longitude !== "number") {
            host.innerHTML = "<div class='stack-item'><h4>Waiting for location</h4><p>Location permission may be missing or the device has not synced coordinates yet.</p></div>";
            return;
        }
        var item = document.createElement("div");
        item.className = "stack-item";
        var mapsUrl = "https://www.google.com/maps?q=" + location.latitude + "," + location.longitude;
        var embedUrl = "https://maps.google.com/maps?q=" + location.latitude + "," + location.longitude + "&z=15&output=embed";
        item.innerHTML =
            "<h4>Current device location</h4>" +
            "<p>Latitude: " + location.latitude.toFixed(6) + "<br>Longitude: " + location.longitude.toFixed(6) + "<br>Updated: " + formatTime(location.lastUpdatedAt) + (location.outOfFence ? "<br><strong>Geo-fence alert: device is outside fence</strong>" : "") + "</p>" +
            "<iframe title='Device map' width='100%' height='220' style='border:0;border-radius:12px;' loading='lazy' referrerpolicy='no-referrer-when-downgrade' src='" + embedUrl + "'></iframe>" +
            "<p><a href='" + mapsUrl + "' target='_blank' rel='noopener noreferrer'>Open in Maps</a></p>";
        host.appendChild(item);
    }

    function renderLocationHistoryPanel(host, history) {
        host.innerHTML = "";
        var entries = Object.keys(history || {}).map(function (key) {
            var point = history[key] || {};
            point.id = key;
            return point;
        }).sort(function (a, b) {
            return (b.capturedAt || 0) - (a.capturedAt || 0);
        }).slice(0, 5);
        if (!entries.length) {
            host.innerHTML = "<div class='stack-item'><h4>No location trail yet</h4><p>Recent movement points will appear here after more syncs.</p></div>";
            return;
        }
        entries.forEach(function (point, index) {
            var item = document.createElement("div");
            item.className = "stack-item";
            item.innerHTML =
                "<h4>" + (index === 0 ? "Latest trail point" : "Trail point") + "</h4>" +
                "<p>" + point.latitude.toFixed(6) + ", " + point.longitude.toFixed(6) + "<br>" + formatTime(point.capturedAt) + "</p>";
            host.appendChild(item);
        });
    }

    function prettifyAction(action) {
        if (!action) {
            return "Audit event";
        }
        return action.replace(/_/g, " ").replace(/\b\w/g, function (char) {
            return char.toUpperCase();
        });
    }

    function setPortalMessage(message) {
        portalMessage.textContent = message;
    }

    function generateCode() {
        return "KID" + Math.random().toString(36).slice(2, 8).toUpperCase();
    }

    function handleError(error) {
        setPortalMessage(error.message || "Something went wrong.");
    }
})();
