package dev.unvoid.originceiler

import android.app.Application
import android.app.KeyguardManager
import android.app.Notification
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.ColorStateList
import android.database.ContentObserver
import android.graphics.Paint
import android.graphics.drawable.Icon
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.service.notification.StatusBarNotification
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.util.Collections
import java.util.WeakHashMap
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

class OriginIslandLiveUpdatesHook {
    /** Switch values with the uptime they were read at; see [settingInt]. */
    private val settingCache = HashMap<String, Pair<Long, Int>>()

    /** Reflected getters, keyed by "class#method". */
    private val methodCache = ConcurrentHashMap<String, Method>()

    fun install(classLoader: ClassLoader) {
        if (overseasHooked.compareAndSet(false, true)) runCatching(::hookOverseasGate).onFailure(XposedBridge::log)
        hookLockIslandVisibility()
        installForLoader(classLoader)
        hookClassLoaderDiscovery()
        hookAlwaysExpanded(classLoader)
    }

    private fun installForLoader(classLoader: ClassLoader) {
        synchronized(hookedLoaders) {
            if (hookedLoaders.containsKey(classLoader)) return
            hookedLoaders[classLoader] = true
        }
        hookAppReminders(classLoader)
        deoptimizeKnownCallers(classLoader)
        runCatching { hookExpandedContentRefresh(classLoader) }.onFailure(XposedBridge::log)
        runCatching { hookIslandUpdateOperation(classLoader) }.onFailure(XposedBridge::log)
        runCatching { hookLiveUpdateDispatch(classLoader) }.onFailure(XposedBridge::log)
        runCatching { hookFlashlightContent(classLoader) }.onFailure(XposedBridge::log)
        runCatching { hookCollapsedMessageAppearance(classLoader) }.onFailure(XposedBridge::log)
        registerFlashlightIsland(classLoader)
        attachCards(0)
    }

    /** Call / OTP / Message cards are mirrored between SystemUI and the island process (see IslandNotificationCards). */
    private fun attachCards(attempt: Int) {
        val application = currentApplication()
        if (application != null) {
            IslandNotificationCards.attach(application)
            ensureColorSettingsObserver(application)
            return
        }
        if (attempt < 30) mainHandler.postDelayed({ attachCards(attempt + 1) }, 500L)
    }

    private fun hookLockIslandVisibility() {
        if (!lockVisibilityHooked.compareAndSet(false, true)) return
        XposedBridge.hookAllMethods(View::class.java, "setVisibility", object : XC_MethodHook(Int.MAX_VALUE) {
            override fun beforeHookedMethod(param: MethodHookParam) {
                val view = param.thisObject as? View ?: return
                if (!lockIslandActive.get() || !isLockIslandContainer(view)) return
                if (param.args.firstOrNull() is Int) param.args[0] = View.VISIBLE
            }
        })
        XposedBridge.hookAllMethods(View::class.java, "setAlpha", object : XC_MethodHook(Int.MAX_VALUE) {
            override fun beforeHookedMethod(param: MethodHookParam) {
                val view = param.thisObject as? View ?: return
                if (!lockIslandActive.get() || !isLockIslandContainer(view)) return
                if (param.args.firstOrNull() is Float) param.args[0] = 1f
            }
        })
    }

    private fun isLockIslandContainer(view: View): Boolean {
        return view.javaClass.name in setOf(
            DYNAMIC_CAPSULE_CLASS,
            "com.vivo.systemuiplugin.superx.statusbar.CapsuleFrameLayout"
        )
    }

    private fun hookClassLoaderDiscovery() {
        if (!classLoaderHooked.compareAndSet(false, true)) return
        XposedBridge.hookAllMethods(ClassLoader::class.java, "loadClass", object : XC_MethodHook() {
            override fun afterHookedMethod(param: MethodHookParam) {
                val loaded = param.getResult() as? Class<*> ?: return
                val name = loaded.name
                if (name == PLUGIN_LISTENER_CLASS ||
                    name == LIVE_POLICY_CLASS ||
                    name == DYNAMIC_CAPSULE_CLASS ||
                    name == CONTAINER_ANIMATOR_CLASS ||
                    name == LEFT_TEMPLATE_CLASS
                ) {
                    loaded.classLoader?.let { loader -> runCatching { installForLoader(loader) }.onFailure(XposedBridge::log) }
                }
            }
        })
    }

    private fun hookOverseasGate() {
        val type = Class.forName("android.os.FtBuild", false, null)
        val method = type.getDeclaredMethod("isOverSeas").apply { isAccessible = true }
        deoptimize(method)
        XposedBridge.hookAllMethods(type, "isOverSeas", object : XC_MethodHook(Int.MAX_VALUE) {
            override fun beforeHookedMethod(param: MethodHookParam) {
                if (islandFeaturesEnabled() && relevantCaller()) param.setResult(true)
            }
        })
    }

    private fun hookAppReminders(classLoader: ClassLoader) {
        runCatching {
            val type = Class.forName(
                "com.vivo.systemui.statusbar.notification.settings.island.controllers.AppReminderPreferenceController",
                false,
                classLoader
            )
            type.getDeclaredMethod("isAvailable").apply {
                isAccessible = true
                deoptimize(this)
            }
            XposedBridge.hookAllMethods(type, "isAvailable", object : XC_MethodHook(Int.MAX_VALUE) {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    if (islandFeaturesEnabled()) param.setResult(true)
                }
            })
        }.onFailure(XposedBridge::log)
        runCatching {
            val settingsType = Class.forName(
                "com.vivo.systemui.statusbar.notification.settings.AtomIslandSettings",
                false,
                classLoader
            )
            val resourcesType = Class.forName(
                "com.vivo.systemuiplugin.systemuisettings.R\$xml",
                false,
                classLoader
            )
            val resourceId = resourcesType.getDeclaredField("vivo_overseas_island_settings").apply { isAccessible = true }.getInt(null)
            settingsType.getDeclaredMethod("getPreferenceScreenResId").apply {
                isAccessible = true
                deoptimize(this)
            }
            XposedBridge.hookAllMethods(settingsType, "getPreferenceScreenResId", object : XC_MethodHook(Int.MAX_VALUE) {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    if (islandFeaturesEnabled()) param.setResult(resourceId)
                }
            })
        }.onFailure(XposedBridge::log)
    }

    private fun findDynamicCapsuleClass(classLoader: ClassLoader): Class<*>? =
        runCatching { Class.forName(DYNAMIC_CAPSULE_CLASS, false, classLoader) }.getOrNull()
            ?: runCatching { Class.forName("com.vivo.systemuiplugin.superx.statusbar.DynamicCapsuleContainer", false, classLoader) }.getOrNull()

    private fun hookExpandedContentRefresh(classLoader: ClassLoader) {
        val type = findDynamicCapsuleClass(classLoader) ?: run {
            XposedBridge.log("OriginCeiler-Island: DynamicCapsuleContainer class not found on ${Build.MODEL}")
            return
        }
        val updateMethod = runCatching {
            type.getDeclaredMethod("updateDataDisplay", Int::class.javaPrimitiveType, Boolean::class.javaPrimitiveType).apply { isAccessible = true }
        }.getOrNull() ?: run {
            type.declaredMethods.firstOrNull {
                it.parameterTypes.size == 2 &&
                    it.parameterTypes[0] == Int::class.javaPrimitiveType &&
                    it.parameterTypes[1] == Boolean::class.javaPrimitiveType
            }?.apply { isAccessible = true }
        }
        if (updateMethod == null) {
            XposedBridge.log("OriginCeiler-Island: updateDataDisplay method not found on DynamicCapsuleContainer for ${Build.MODEL}")
            return
        }
        deoptimize(updateMethod)
        XposedBridge.hookAllMethods(type, updateMethod.name, object : XC_MethodHook() {
            override fun afterHookedMethod(param: MethodHookParam) {
                val target = param.thisObject as? View ?: return
                trackCapsuleContainer(target)
                applyMessageAppearanceToContainer(target)
                if (!islandFeaturesEnabled() || param.args.firstOrNull() != 4) return
                target.postDelayed({
                    runCatching {
                        type.getDeclaredMethod("requestContentUpdate").apply { isAccessible = true }.invoke(target)
                    }
                    applyMessageAppearanceToContainer(target)
                }, 150L)
            }
        })
    }

    /**
     * 收起态消息胶囊与展开态外层容器的自定义背景色 + 字体颜色挂钩：
     * 1. `ContainerAnimatorCommon.getPaintColor` 与内部画笔：当容器正在显示消息时，将胶囊黑色底替换为自定义消息背景色；非消息时还原系统原色。
     * 2. `CapsuleContentView`（收起态）与 `AtomMainIslandLeftTemplate` / `AtomSideIslandTemplate`：当显示消息时将文字与单色消息图标染为目标字体色，并在复用给非消息胶囊时精确还原原色。
     */
    private fun hookCollapsedMessageAppearance(classLoader: ClassLoader) {
        // 1. Hook ContainerAnimatorCommon.getPaintColor + track mContainer / Paint fields
        runCatching {
            val animClass = Class.forName(CONTAINER_ANIMATOR_CLASS, false, classLoader)
            val hookNow = synchronized(hookedAnimatorClasses) {
                if (hookedAnimatorClasses.containsKey(animClass)) false
                else {
                    hookedAnimatorClasses[animClass] = true
                    true
                }
            }
            if (hookNow) {
                val containerField = findFieldInHierarchy(animClass, "mContainer")
                val paintFields = collectPaintFields(animClass)
                val getPaintColor = findMethodInHierarchy(animClass, "getPaintColor")
                if (getPaintColor != null) {
                    XposedBridge.hookMethod(getPaintColor, object : XC_MethodHook() {
                        override fun afterHookedMethod(param: MethodHookParam) {
                            val animator = param.thisObject ?: return
                            val container = runCatching { containerField?.get(animator) as? View }.getOrNull() ?: return
                            ensureColorSettingsObserver(container.context)
                            IslandCapsuleColorBridge.markOuterPaintManaged(container)
                            trackCapsuleContainer(container, animator, paintFields)
                            val customBg = cachedMsgBgColor
                            if (customBg != MessageIslandColors.AUTO &&
                                messagesEnabled() &&
                                IslandNotificationCards.containsMessageContent(container)
                            ) {
                                param.result = customBg
                            }
                        }
                    })
                    XposedBridge.log("OriginCeiler-Island: ContainerAnimatorCommon.getPaintColor hooked")
                }
            }
        }

        // 2. Hook DynamicCapsuleContainer.dispatchDraw so cached Paint fields update on every frame transition
        findDynamicCapsuleClass(classLoader)?.let { containerClass ->
            val hookNow = synchronized(hookedContainerDrawClasses) {
                if (hookedContainerDrawClasses.containsKey(containerClass)) false
                else {
                    hookedContainerDrawClasses[containerClass] = true
                    true
                }
            }
            if (hookNow) {
                val containerPaintFields = collectPaintFields(containerClass)
                XposedBridge.hookAllMethods(View::class.java, "dispatchDraw", object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val view = param.thisObject as? View ?: return
                        if (!containerClass.isInstance(view)) return
                        ensureColorSettingsObserver(view.context)
                        trackCapsuleContainer(view, extraPaints = containerPaintFields)
                        syncContainerPaints(view, containerPaintFields)
                    }
                })
            }
        }

        // 3. Hook AtomMainIslandLeftTemplate & AtomSideIslandTemplate updates so collapsed TextViews get styled right after vivo binds text
        for (templateName in arrayOf(LEFT_TEMPLATE_CLASS, SIDE_TEMPLATE_CLASS)) {
            val templateClass = runCatching { Class.forName(templateName, false, classLoader) }.getOrNull() ?: continue
            val hookNow = synchronized(hookedTemplateClasses) {
                if (hookedTemplateClasses.containsKey(templateClass)) false
                else {
                    hookedTemplateClasses[templateClass] = true
                    true
                }
            }
            if (!hookNow) continue
            val viewFields = templateClass.declaredFields.filter { View::class.java.isAssignableFrom(it.type) }
                .onEach { it.isAccessible = true }
            templateClass.declaredMethods
                .filter { it.name.contains("update", ignoreCase = true) || it.name.contains("bind", ignoreCase = true) }
                .forEach { method ->
                    XposedBridge.hookMethod(method, object : XC_MethodHook() {
                        override fun afterHookedMethod(param: MethodHookParam) {
                            val instance = param.thisObject ?: return
                            val views = viewFields.mapNotNull { f -> runCatching { f.get(instance) as? View }.getOrNull() }
                            views.forEach { v ->
                                val root = findCapsuleRoot(v) ?: v
                                applyMessageAppearanceToContainer(root)
                            }
                        }
                    })
                }
        }
    }

    /**
     * 消息上岛时收掉系统的 heads-up 横幅。
     */
    fun hookMessageHeadsUp(classLoader: ClassLoader) {
        if (!headsUpHooked.compareAndSet(false, true)) return
        var hooked = false
        for (name in HEADS_UP_PROVIDERS) {
            val type = runCatching { Class.forName(name, false, classLoader) }.getOrNull() ?: continue
            runCatching {
                val methods = XposedBridge.hookAllMethods(type, "shouldHeadsUp", object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        if (!suppressBanner()) return
                        if (isIslandMessage(param.args.firstOrNull())) param.result = false
                    }
                })
                if (methods.isNotEmpty()) {
                    hooked = true
                    XposedBridge.log("OriginCeiler-Island: heads-up decision hooked on $name (${methods.size})")
                }
            }.onFailure(XposedBridge::log)
        }
        for (name in HEADS_UP_MANAGERS) {
            val type = runCatching { Class.forName(name, false, classLoader) }.getOrNull() ?: continue
            for (method in HEADS_UP_METHODS) {
                runCatching {
                    val methods = XposedBridge.hookAllMethods(type, method, object : XC_MethodHook() {
                        override fun beforeHookedMethod(param: MethodHookParam) {
                            if (!suppressBanner()) return
                            if (!isIslandMessage(param.args.firstOrNull())) return
                            val boolean = (param.method as? Method)?.returnType == Boolean::class.javaPrimitiveType
                            param.result = if (boolean) false else null
                        }
                    })
                    if (methods.isNotEmpty()) {
                        hooked = true
                        XposedBridge.log("OriginCeiler-Island: heads-up $method hooked on $name (${methods.size})")
                    }
                }.onFailure(XposedBridge::log)
            }
        }
        if (!hooked) XposedBridge.log("OriginCeiler-Island: heads-up suppression target not found")
    }

    private fun suppressBanner(): Boolean = messagesEnabled() && hideBannerEnabled()

    private fun hideBannerEnabled(): Boolean = settingInt(SETTING_HIDE_BANNER, 1) == 1

    private fun isIslandMessage(entry: Any?): Boolean {
        entry ?: return false
        val sbn = runCatching {
            methodOf(entry.javaClass, "getSbn")?.invoke(entry) as? StatusBarNotification
        }.getOrNull() ?: return false
        return runCatching { IslandNotificationCards.isMessage(sbn.notification) }.getOrDefault(false)
    }

    private fun hookLiveUpdateDispatch(classLoader: ClassLoader) {
        val listenerType = Class.forName(PLUGIN_LISTENER_CLASS, false, classLoader)
        synchronized(hookedDispatchClasses) {
            if (hookedDispatchClasses.containsKey(listenerType)) return
            hookedDispatchClasses[listenerType] = true
        }
        XposedBridge.hookAllMethods(listenerType, "onNotificationPosted", object : XC_MethodHook(Int.MAX_VALUE) {
            override fun afterHookedMethod(param: MethodHookParam) {
                val sbn = param.args.filterIsInstance<StatusBarNotification>().firstOrNull() ?: return
                if (handleNotificationCard(classLoader, sbn)) return
                val notification = sbn.notification
                if (convertedProgressKeys.contains(sbn.key) &&
                    (!isProgressNotification(notification) || isFinishedProgress(notification))
                ) {
                    runCatching { removeFromNativeIsland(classLoader, sbn.key) }.onFailure(XposedBridge::log)
                    convertedProgressKeys.remove(sbn.key)
                    return
                }
                when {
                    enabled() && isLiveUpdate(notification) -> runCatching { sendToNativeIsland(classLoader, sbn, false) }.onFailure(XposedBridge::log)
                    allProgressEnabled() && isProgressNotification(notification) && !isFinishedProgress(notification) -> runCatching {
                        sendToNativeIsland(classLoader, sbn, true)
                    }.onFailure(XposedBridge::log)
                }
            }
        })
        XposedBridge.hookAllMethods(listenerType, "onNotificationRemoved", object : XC_MethodHook() {
            override fun afterHookedMethod(param: MethodHookParam) {
                val sbn = param.args.filterIsInstance<StatusBarNotification>().firstOrNull() ?: return
                runCatching { removeSourceCard(classLoader, sbn.key) }.onFailure(XposedBridge::log)
                if (!convertedProgressKeys.remove(sbn.key)) return
                runCatching { removeFromNativeIsland(classLoader, sbn.key) }.onFailure(XposedBridge::log)
            }
        })
    }

    private fun hookFlashlightContent(classLoader: ClassLoader) {
        val contentType = runCatching { Class.forName(CAPSULE_CONTENT_CLASS, false, classLoader) }.getOrNull()
            ?: runCatching { Class.forName("com.vivo.systemuiplugin.superx.statusbar.CapsuleContentView", false, classLoader) }.getOrNull()
            ?: run {
                XposedBridge.log("OriginCeiler-Island: CapsuleContentView class not found on ${Build.MODEL}")
                return
            }
        synchronized(hookedFlashlightContentClasses) {
            if (hookedFlashlightContentClasses.containsKey(contentType)) return
            hookedFlashlightContentClasses[contentType] = true
        }
        XposedBridge.hookAllMethods(contentType, "setContentView", object : XC_MethodHook(Int.MAX_VALUE) {
            override fun beforeHookedMethod(param: MethodHookParam) {
                val host = param.thisObject as? View ?: return
                IslandNotificationCards.attach(host.context)
                ensureColorSettingsObserver(host.context)
                val entryName = runCatching { host.resources.getResourceEntryName(host.id) }.getOrNull() ?: return
                if (entryName != "cap_expanded") return
                val incoming = param.args.firstOrNull() as? View
                val flashlight = flashlightEnabled() && incoming != null &&
                    (incoming is FlashlightIslandControlView || containsFlashlightMarker(incoming))
                host.layoutParams?.let { params ->
                    val width = if (flashlight) ViewGroup.LayoutParams.WRAP_CONTENT else ViewGroup.LayoutParams.MATCH_PARENT
                    if (params.width != width) {
                        params.width = width
                        host.layoutParams = params
                    }
                }
                if (flashlight && incoming !is FlashlightIslandControlView) param.args[0] = FlashlightIslandControlView(host.context)
                if (!flashlight && incoming != null && incoming !is CallIslandView && incoming !is OtpIslandView &&
                    incoming !is MessageIslandView &&
                    (callsEnabled() || otpEnabled() || messagesEnabled())
                ) {
                    when (val card = IslandNotificationCards.findIn(incoming)) {
                        is IslandNotificationCards.CallCard -> if (callsEnabled()) param.args[0] = CallIslandView(host.context, card.islandTitle)
                        is IslandNotificationCards.OtpCard -> if (otpEnabled()) param.args[0] = OtpIslandView(host.context, card.islandTitle)
                        is IslandNotificationCards.MessageCard -> if (messagesEnabled()) param.args[0] = MessageIslandView(host.context, card.islandTitle)
                        null -> Unit
                    }
                }
            }

            override fun afterHookedMethod(param: MethodHookParam) {
                val host = param.thisObject as? View ?: return
                val root = findCapsuleRoot(host) ?: host
                applyMessageAppearanceToContainer(root)
                host.post { applyMessageAppearanceToContainer(root) }
            }
        })
    }

    private fun containsFlashlightMarker(view: View): Boolean {
        if (view.contentDescription?.toString()?.contains(FLASHLIGHT_TITLE, true) == true) return true
        if (view is TextView && view.text?.toString()?.contains(FLASHLIGHT_TITLE, true) == true) return true
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) {
                if (containsFlashlightMarker(view.getChildAt(index))) return true
            }
        }
        return false
    }

    private fun registerFlashlightIsland(classLoader: ClassLoader) {
        if (!flashlightEnabled()) return
        runCatching { Class.forName(LIVE_POLICY_CLASS, false, classLoader) }.getOrNull() ?: return
        synchronized(flashlightCallbacks) {
            if (flashlightCallbacks.containsKey(classLoader)) return
        }
        val application = currentApplication() ?: return
        val manager = application.getSystemService(Application.CAMERA_SERVICE) as CameraManager
        val cameraId = FlashlightIslandControlView.flashCameraId(application) ?: return
        if (flashlightOffReceiverRegistered.compareAndSet(false, true)) {
            application.registerReceiver(
                object : BroadcastReceiver() {
                    override fun onReceive(context: Context, intent: Intent) {
                        if (intent.action == ACTION_FLASHLIGHT_OFF) runCatching { manager.setTorchMode(cameraId, false) }
                    }
                },
                IntentFilter(ACTION_FLASHLIGHT_OFF),
                Context.RECEIVER_NOT_EXPORTED
            )
        }
        val handler = Handler(Looper.getMainLooper())
        val callback = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(id: String, enabled: Boolean) {
                if (id != cameraId) return
                handler.post {
                    runCatching {
                        val notification = flashlightNotification()
                        if (enabled) {
                            sendToNativeIsland(classLoader, notification, true)
                        } else {
                            removeFromNativeIsland(classLoader, notification.key)
                            convertedProgressKeys.remove(notification.key)
                        }
                    }.onFailure(XposedBridge::log)
                }
            }
        }
        synchronized(flashlightCallbacks) { flashlightCallbacks[classLoader] = callback }
        runCatching { manager.registerTorchCallback(callback, handler) }.onFailure(XposedBridge::log)
    }

    private fun isLockScreenBean(bean: Any): Boolean {
        if (!lockScreenStateEnabled() || !lockIslandActive.get()) return false
        val sbn = runCatching { methodOf(bean.javaClass, "getSbn")?.invoke(bean) as? StatusBarNotification }.getOrNull()
        if (sbn != null) return sbn.id == LOCK_NOTIFICATION_ID && sbn.tag == LOCK_TAG
        val notificationId = runCatching { methodOf(bean.javaClass, "getNotificationId")?.invoke(bean)?.toString() }.getOrNull()
        return notificationId?.contains(LOCK_TAG) == true
    }

    private fun flashlightNotification(): StatusBarNotification {
        val application = currentApplication() ?: error("Application is unavailable")
        val packageName = "com.android.systemui"
        val packageInfo = application.packageManager.getApplicationInfo(packageName, 0)
        val maximum = FlashlightIslandControlView.maximumStrength(application).coerceAtLeast(1)
        val progress = Settings.Global.getInt(application.contentResolver, FlashlightIslandControlView.SETTING_STRENGTH, maximum)
            .coerceIn(1, maximum)
        val icon = Icon.createWithResource(BuildConfig.APPLICATION_ID, R.drawable.ic_flashlight_island_on)
        val style = Notification.ProgressStyle()
            .addProgressSegment(Notification.ProgressStyle.Segment(maximum))
            .setProgress(progress)
            .setStyledByProgress(true)
        val notification = Notification.Builder(application, FLASHLIGHT_TAG)
            .setSmallIcon(icon)
            .setContentTitle(FLASHLIGHT_TITLE)
            .setContentText(FLASHLIGHT_TITLE)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setStyle(style)
            .build()
        notification.extras.putString(Notification.EXTRA_TEMPLATE, "android.app.Notification\$ProgressStyle")
        notification.extras.putInt("progress_style_business_type", 1)
        notification.extras.putString("island.superx.landingInfo", packageName)
        notification.extras.putParcelable("island.superx.leftInfo.icon", icon)
        notification.extras.putCharSequence("island.superx.leftInfo.content", "")
        return StatusBarNotification(
            packageName,
            packageName,
            FLASHLIGHT_NOTIFICATION_ID,
            FLASHLIGHT_TAG,
            packageInfo.uid,
            0,
            0,
            notification,
            android.os.UserHandle.getUserHandleForUid(packageInfo.uid),
            System.currentTimeMillis()
        )
    }

    /** Calls, messages and one-time codes: returns true when the notification was turned into an island card. */
    private fun handleNotificationCard(classLoader: ClassLoader, sbn: StatusBarNotification): Boolean {
        if (sbn.tag?.startsWith("originceiler_") == true) return false
        val notification = sbn.notification
        if (callsEnabled() && IslandNotificationCards.isCall(notification)) {
            runCatching { showCallCard(classLoader, sbn) }.onFailure(XposedBridge::log)
            return true
        }
        if (cardSources[sbn.key]?.tag == CALL_TAG) runCatching { removeSourceCard(classLoader, sbn.key) }
        if (messagesEnabled() && IslandNotificationCards.isMessage(notification)) {
            runCatching { showMessageCard(classLoader, sbn) }.onFailure(XposedBridge::log)
            return true
        }
        if (otpEnabled()) {
            val code = IslandNotificationCards.extractOtp(notification) ?: return false
            runCatching { showOtpCard(classLoader, sbn, code) }.onFailure(XposedBridge::log)
            return true
        }
        return false
    }

    private fun showCallCard(classLoader: ClassLoader, sbn: StatusBarNotification) {
        currentApplication()?.let {
            IslandNotificationCards.attach(it)
            ensureColorSettingsObserver(it)
        }
        val existing = cardSources[sbn.key]
        if (existing == null && nativeTracks(classLoader, sbn.key)) return
        val notification = sbn.notification
        val name = IslandNotificationCards.callName(notification) ?: appLabel(sbn.packageName)
        val actions = IslandNotificationCards.callActions(notification)
        val chronometerBase = IslandNotificationCards.callChronometerBase(notification)
        val subtitle = notification.extras.getCharSequence(Notification.EXTRA_TEXT)
        val title = existing?.title ?: (IslandNotificationCards.MARKER + name)
        val signature = listOf(name, subtitle, chronometerBase != null, actions.joinToString { "${it.kind}:${it.label}" }).joinToString("|")
        IslandNotificationCards.put(
            IslandNotificationCards.CallCard(
                title,
                onDismiss = { mainHandler.post { runCatching { removeSourceCard(classLoader, sbn.key) } } },
                packageName = sbn.packageName,
                name = name,
                subtitle = subtitle,
                chronometerBase = chronometerBase,
                avatar = IslandNotificationCards.callAvatar(notification),
                contentIntent = notification.contentIntent,
                actions = actions
            )
        )
        if (existing != null && existing.signature == signature) return
        val synthetic = cardNotification(sbn, CALL_TAG, title, R.drawable.ic_island_call, "")
        cardSources[sbn.key] = SourceCard(CALL_TAG, title, synthetic.key, signature)
        sendToNativeIsland(classLoader, synthetic, true)
    }

    private fun showMessageCard(classLoader: ClassLoader, sbn: StatusBarNotification) {
        val app = currentApplication()
        if (app != null) {
            IslandNotificationCards.attach(app)
            ensureColorSettingsObserver(app)
            refreshCachedMessageColors(app)
        }
        val notification = sbn.notification
        val text = IslandNotificationCards.messageText(notification) ?: return
        val sender = IslandNotificationCards.messageSender(notification) ?: appLabel(sbn.packageName)
        val signature = "$sender|$text"
        val existing = cardSources[sbn.key]
        if (existing != null && existing.signature == signature) return
        if (existing != null) removeSourceCard(classLoader, sbn.key)

        val capsule = if (text.length > 48) text.subSequence(0, 48).toString() + "…" else text.toString()
        val title = IslandNotificationCards.MSG_MARKER + sender
        val markedCapsule = IslandNotificationCards.MSG_MARKER + capsule

        IslandNotificationCards.put(
            IslandNotificationCards.MessageCard(
                title,
                onDismiss = { mainHandler.post { runCatching { removeSourceCard(classLoader, sbn.key) } } },
                packageName = sbn.packageName,
                appLabel = appLabel(sbn.packageName),
                sender = sender,
                text = text,
                capsuleText = capsule,
                contentIntent = notification.contentIntent
            )
        )
        val resolved = MessageIslandColors.resolve(0xCC000000.toInt(), cachedMsgBgColor, cachedMsgTextColor)
        val iconTint = if (resolved.capsuleTextColor != MessageIslandColors.AUTO) resolved.capsuleTextColor else null
        val synthetic = cardNotification(sbn, MSG_TAG, title, R.drawable.ic_island_message, markedCapsule, iconTint)
        cardSources[sbn.key] = SourceCard(MSG_TAG, title, synthetic.key, signature)
        sendToNativeIsland(classLoader, synthetic, true)
        mainHandler.postDelayed({
            if (cardSources[sbn.key]?.title == title) runCatching { removeSourceCard(classLoader, sbn.key) }
        }, MSG_TIMEOUT)
    }

    private fun showOtpCard(classLoader: ClassLoader, sbn: StatusBarNotification, code: String) {
        currentApplication()?.let {
            IslandNotificationCards.attach(it)
            ensureColorSettingsObserver(it)
        }
        val existing = cardSources[sbn.key]
        if (existing != null && existing.signature == code) return
        if (existing != null) removeSourceCard(classLoader, sbn.key)
        val title = IslandNotificationCards.MARKER + IslandNotificationCards.MARKER + code
        IslandNotificationCards.put(
            IslandNotificationCards.OtpCard(
                title,
                onDismiss = { mainHandler.post { runCatching { removeSourceCard(classLoader, sbn.key) } } },
                packageName = sbn.packageName,
                appLabel = appLabel(sbn.packageName),
                code = code,
                contentIntent = sbn.notification.contentIntent
            )
        )
        val synthetic = cardNotification(sbn, OTP_TAG, title, R.drawable.ic_island_otp, code)
        cardSources[sbn.key] = SourceCard(OTP_TAG, title, synthetic.key, code)
        sendToNativeIsland(classLoader, synthetic, true)
        mainHandler.postDelayed({
            if (cardSources[sbn.key]?.title == title) runCatching { removeSourceCard(classLoader, sbn.key) }
        }, OTP_TIMEOUT)
    }

    private fun removeSourceCard(classLoader: ClassLoader, sourceKey: String) {
        val entry = cardSources.remove(sourceKey) ?: return
        IslandNotificationCards.remove(entry.title)
        convertedProgressKeys.remove(entry.syntheticKey)
        removeFromNativeIsland(classLoader, entry.syntheticKey)
        mainHandler.post { refreshTrackedCapsuleContainers() }
    }

    private fun nativeTracks(classLoader: ClassLoader, key: String): Boolean = runCatching {
        val policyType = Class.forName(LIVE_POLICY_CLASS, false, classLoader)
        val policy = policyType.getDeclaredMethod("getInstance").apply { isAccessible = true }.invoke(null)
        (policyType.getDeclaredField("mCurrentShowChipsNotisInfo").apply { isAccessible = true }.get(policy) as? Map<*, *>)
            ?.containsKey(key) == true
    }.getOrDefault(false)

    private fun appLabel(packageName: String): CharSequence {
        val application = currentApplication() ?: return packageName
        return runCatching {
            application.packageManager.getApplicationLabel(application.packageManager.getApplicationInfo(packageName, 0))
        }.getOrDefault(packageName)
    }

    private fun cardNotification(
        source: StatusBarNotification,
        tag: String,
        title: String,
        iconRes: Int,
        leftContent: CharSequence,
        iconTint: Int? = null
    ): StatusBarNotification {
        val application = currentApplication() ?: error("Application is unavailable")
        val packageName = "com.android.systemui"
        val packageInfo = application.packageManager.getApplicationInfo(packageName, 0)
        val icon = Icon.createWithResource(BuildConfig.APPLICATION_ID, iconRes).apply {
            if (iconTint != null) setTint(iconTint)
        }
        val style = Notification.ProgressStyle()
            .addProgressSegment(Notification.ProgressStyle.Segment(1))
            .setProgress(1)
            .setStyledByProgress(true)
        val notification = Notification.Builder(application, tag)
            .setSmallIcon(icon)
            .setContentTitle(title)
            .setContentText(title)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setStyle(style)
            .build()
        notification.extras.putString(Notification.EXTRA_TEMPLATE, "android.app.Notification\$ProgressStyle")
        notification.extras.putInt("progress_style_business_type", 1)
        notification.extras.putBoolean("notification.superx.showNotify", false)
        notification.extras.putString("island.superx.landingInfo", packageName)
        notification.extras.putParcelable("island.superx.leftInfo.icon", icon)
        notification.extras.putCharSequence("island.superx.leftInfo.content", leftContent)
        return StatusBarNotification(
            packageName,
            packageName,
            source.key.hashCode(),
            tag,
            packageInfo.uid,
            0,
            0,
            notification,
            android.os.UserHandle.getUserHandleForUid(packageInfo.uid),
            System.currentTimeMillis()
        )
    }

    private fun removeFromNativeIsland(classLoader: ClassLoader, notificationKey: String) {
        val policyType = Class.forName(LIVE_POLICY_CLASS, false, classLoader)
        val policy = policyType.getDeclaredMethod("getInstance").apply { isAccessible = true }.invoke(null)
        policyType.getDeclaredMethod("deleteNotification", String::class.java)
            .apply { isAccessible = true }
            .invoke(policy, notificationKey)
    }

    private fun hookIslandUpdateOperation(classLoader: ClassLoader) {
        val proxyType = Class.forName(ISLAND_SERVICE_PROXY_CLASS, false, classLoader)
        synchronized(hookedIslandProxyClasses) {
            if (hookedIslandProxyClasses.containsKey(proxyType)) return
            hookedIslandProxyClasses[proxyType] = true
        }
        XposedBridge.hookAllMethods(proxyType, "postIslandDataBean", object : XC_MethodHook(Int.MAX_VALUE) {
            override fun beforeHookedMethod(param: MethodHookParam) {
                val bean = param.args.firstOrNull() ?: return
                if (isLockScreenBean(bean)) {
                    bean.javaClass.getMethod("setForceShowIsland", Boolean::class.javaPrimitiveType).invoke(bean, true)
                    bean.javaClass.getMethod("setForceShowCardInKeyguard", Boolean::class.javaPrimitiveType).invoke(bean, true)
                }
                val operation = convertedProgressOperation.get() ?: return
                bean.javaClass.methods.firstOrNull {
                    it.name == "setOperation" && it.parameterTypes.contentEquals(arrayOf(Int::class.javaPrimitiveType))
                }?.invoke(bean, operation)
            }
        })
    }

    private fun sendToNativeIsland(classLoader: ClassLoader, source: StatusBarNotification, convertProgress: Boolean) {
        val policyType = Class.forName(LIVE_POLICY_CLASS, false, classLoader)
        val policy = policyType.getDeclaredMethod("getInstance").apply { isAccessible = true }.invoke(null)
        val tracked = policyType.getDeclaredField("mCurrentShowChipsNotisInfo").apply { isAccessible = true }
            .get(policy) as? Map<*, *>
        if (!convertProgress && tracked?.containsKey(source.key) == true) {
            if (allProgressEnabled() && isProgressNotification(source.notification)) convertedProgressKeys.add(source.key)
            return
        }
        val isConvertedUpdate = convertProgress && convertedProgressKeys.contains(source.key)
        val sbn = if (convertProgress) convertedProgressNotification(source, isConvertedUpdate) else source
        val template = sbn.notification.extras.getString(Notification.EXTRA_TEMPLATE).orEmpty()
        if (convertProgress) convertedProgressOperation.set(if (isConvertedUpdate) 1 else 0)
        try {
            if (template.endsWith("\$ProgressStyle")) {
                policyType.getDeclaredMethod("handleProgressStyleNotification", StatusBarNotification::class.java, Boolean::class.javaPrimitiveType)
                    .apply { isAccessible = true }
                    .invoke(policy, sbn, false)
            } else {
                policyType.getDeclaredMethod("handleOnGoingNotification", StatusBarNotification::class.java)
                    .apply { isAccessible = true }
                    .invoke(policy, sbn)
            }
        } finally {
            if (convertProgress) convertedProgressOperation.remove()
        }
        if (convertProgress || (allProgressEnabled() && isProgressNotification(source.notification))) {
            convertedProgressKeys.add(source.key)
        }
    }

    private fun convertedProgressNotification(source: StatusBarNotification, update: Boolean): StatusBarNotification {
        val application = currentApplication() ?: error("Application is unavailable")
        val original = source.notification
        val extras = original.extras
        val maximum = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 100).coerceAtLeast(1)
        val progress = extras.getInt(Notification.EXTRA_PROGRESS, 0).coerceIn(0, maximum)
        val indeterminate = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
        val style = Notification.ProgressStyle()
            .addProgressSegment(Notification.ProgressStyle.Segment(maximum))
            .setProgress(progress)
            .setProgressIndeterminate(indeterminate)
            .setStyledByProgress(true)
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)
            ?: runCatching {
                val info = application.packageManager.getApplicationInfo(source.packageName, 0)
                application.packageManager.getApplicationLabel(info)
            }.getOrNull()
            ?: source.packageName
        val content = extras.getCharSequence(Notification.EXTRA_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_SUB_TEXT)
            ?: if (indeterminate) "进行中" else "$progress / $maximum"
        val icon = original.smallIcon ?: runCatching {
            val info = application.packageManager.getApplicationInfo(source.packageName, 0)
            Icon.createWithResource(source.packageName, info.icon)
        }.getOrNull()
        val builder = Notification.Builder(application, original.channelId.orEmpty())
            .setContentTitle(title)
            .setContentText(content)
            .setContentIntent(original.contentIntent)
            .setDeleteIntent(original.deleteIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setWhen(original.`when`)
            .setShowWhen(original.`when` > 0L)
            .setColor(original.color)
            .setStyle(style)
        if (icon != null) builder.setSmallIcon(icon)
        val converted = builder.build()
        converted.extras.putAll(original.extras)
        converted.extras.putString(Notification.EXTRA_TEMPLATE, "android.app.Notification\$ProgressStyle")
        converted.extras.putInt("notification.superx.operation", if (update) 1 else 0)
        converted.extras.putBoolean("notification.superx.showNotify", false)
        converted.extras.putInt("notification.superx.template", 1)
        converted.extras.putParcelable("notification.superx.clickResp", original.contentIntent)
        converted.extras.putString("notification.superx.scene", "PROGRESS")
        converted.extras.putBundle("notification.superx.baseInfos", Bundle().apply {
            putParcelable("notification.superx.baseInfos.icon", icon)
            putCharSequence("notification.superx.baseInfos.title", title)
            putCharSequence("notification.superx.baseInfos.content", content)
        })
        return StatusBarNotification(
            source.packageName,
            source.opPkg,
            source.id,
            source.tag,
            source.uid,
            0,
            0,
            converted,
            source.user,
            source.postTime
        )
    }

    private fun hookAlwaysExpanded(classLoader: ClassLoader) {
        val rowType = runCatching {
            Class.forName("com.android.systemui.statusbar.notification.row.ExpandableNotificationRow", false, classLoader)
        }.getOrNull() ?: return
        synchronized(hookedRowClasses) {
            if (hookedRowClasses.containsKey(rowType)) return
            hookedRowClasses[rowType] = true
        }
        listOf("setUserExpanded", "setSystemExpanded", "setExpandable").forEach { methodName ->
            XposedBridge.hookAllMethods(rowType, methodName, object : XC_MethodHook(Int.MAX_VALUE) {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    if (!enabled() || !isLiveUpdateRow(param.thisObject)) return
                    if (param.args.isNotEmpty() && param.args[0] is Boolean) param.args[0] = true
                }
            })
        }
        listOf("onNotificationUpdated", "updateNotification", "resetUserExpansion").forEach { methodName ->
            XposedBridge.hookAllMethods(rowType, methodName, object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    if (enabled() && isLiveUpdateRow(param.thisObject)) forceExpanded(param.thisObject)
                }
            })
        }
    }

    private fun isLiveUpdateRow(row: Any): Boolean {
        val sbn = runCatching {
            row.javaClass.getMethod("getStatusBarNotification").invoke(row) as? StatusBarNotification
        }.getOrNull() ?: return false
        return isLiveUpdate(sbn.notification)
    }

    private fun forceExpanded(row: Any) {
        row.javaClass.methods.firstOrNull {
            it.name == "setSystemExpanded" && it.parameterTypes.size == 1 && it.parameterTypes[0] == Boolean::class.javaPrimitiveType
        }?.invoke(row, true)
        row.javaClass.methods.firstOrNull {
            it.name == "setUserExpanded" && it.parameterTypes.size == 1 && it.parameterTypes[0] == Boolean::class.javaPrimitiveType
        }?.invoke(row, true)
        (row as? View)?.requestLayout()
    }

    private fun isLiveUpdate(notification: Notification): Boolean {
        if (Build.VERSION.SDK_INT < 36) return false
        if (notification.flags and Notification.FLAG_PROMOTED_ONGOING != 0) return true
        return notification.extras.getBoolean(Notification.EXTRA_REQUEST_PROMOTED_ONGOING, false) &&
            notification.flags and Notification.FLAG_ONGOING_EVENT != 0
    }

    private fun deoptimizeKnownCallers(classLoader: ClassLoader) {
        val classes = listOf(
            "com.vivo.systemuiplugin.superx.notification.ongoing.SuperXOnGoingNotificationPolicy\$1",
            "com.vivo.systemuiplugin.superx.notification.ongoing.SuperXOnGoingNotificationPolicy",
            "com.vivo.systemuiplugin.superx.statusbar.CapsuleFrameLayout",
            "com.vivo.island.SuperXNotificationDataController",
            LEFT_TEMPLATE_CLASS,
            SIDE_TEMPLATE_CLASS,
            "com.android.systemui.statusbar.notification.headsup.HeadsUpManagerImpl",
            "com.android.systemui.statusbar.notification.collection.coordinator.HeadsUpCoordinator"
        )
        classes.forEach { name ->
            runCatching {
                Class.forName(name, false, classLoader).declaredMethods
                    .filter { relevantMethod(name, it) }
                    .forEach {
                        it.isAccessible = true
                        deoptimize(it)
                    }
            }.onFailure(XposedBridge::log)
        }
    }

    private fun relevantMethod(className: String, method: Method): Boolean {
        val name = method.name
        return when {
            className.endsWith("SuperXOnGoingNotificationPolicy\$1") -> name == "onSuperXNotificationArrived" || name == "onSuperXNotificationRemoved"
            className.endsWith("SuperXOnGoingNotificationPolicy") -> name == "handlePackageDied" || name == "onHeadsUpNotificationArrived" || name == "isOverseasTravel"
            className.endsWith("CapsuleFrameLayout") -> name.contains("lambda\$new")
            className.endsWith("SuperXNotificationDataController") -> name == "notifyArrived"
            className.endsWith("AtomMainIslandLeftTemplate") || className.endsWith("AtomSideIslandTemplate") -> name.contains("update") || name.contains("lambda\$")
            className.endsWith("HeadsUpManagerImpl") -> name == "showNotification"
            className.endsWith("HeadsUpCoordinator") -> true
            else -> false
        }
    }

    private fun deoptimize(method: Method) {
        runCatching {
            XposedBridge::class.java.getDeclaredMethod("deoptimizeMethod", java.lang.reflect.Member::class.java)
                .invoke(null, method)
        }.onFailure(XposedBridge::log)
    }

    private fun relevantCaller(): Boolean {
        return Thread.currentThread().stackTrace.any { element ->
            val name = element.className
            name.startsWith("com.vivo.island.") ||
                name.startsWith("com.vivo.systemui.statusbar.notification.settings.island.") ||
                (name == LIVE_POLICY_CLASS && element.methodName == "isOverseasTravel")
        }
    }

    private fun enabled(): Boolean = settingInt(SETTING_ENABLED, 0) == 1
    private fun allProgressEnabled(): Boolean = settingInt(SETTING_ALL_PROGRESS, 0) == 1
    private fun flashlightEnabled(): Boolean = settingInt(SETTING_FLASHLIGHT, 0) == 1
    private fun lockScreenStateEnabled(): Boolean = settingInt(SETTING_LOCK_SCREEN_STATE, 0) == 1
    private fun callsEnabled(): Boolean = settingInt(SETTING_CALLS, 0) == 1
    private fun otpEnabled(): Boolean = settingInt(SETTING_OTP, 0) == 1
    private fun messagesEnabled(): Boolean = settingInt(SETTING_MESSAGES, 0) == 1

    private fun settingInt(key: String, fallback: Int): Int {
        val now = SystemClock.elapsedRealtime()
        synchronized(settingCache) {
            settingCache[key]?.let { (at, value) -> if (now - at < 1000L) return value }
        }
        val application = currentApplication() ?: return fallback
        val value = runCatching {
            Settings.Global.getInt(application.contentResolver, key, fallback)
        }.getOrDefault(fallback)
        synchronized(settingCache) { settingCache[key] = now to value }
        return value
    }

    private fun methodOf(type: Class<*>, name: String): Method? {
        val key = type.name + "#" + name
        methodCache[key]?.let { return it }
        val method = runCatching { type.getMethod(name) }.getOrNull() ?: return null
        methodCache[key] = method
        return method
    }

    private fun islandFeaturesEnabled(): Boolean =
        enabled() || allProgressEnabled() || flashlightEnabled() || callsEnabled() || otpEnabled() || messagesEnabled()

    private fun currentApplication(): Application? {
        return runCatching {
            Class.forName("android.app.ActivityThread").getDeclaredMethod("currentApplication").invoke(null) as? Application
        }.getOrNull()
    }

    companion object {
        const val SETTING_ENABLED = "originceiler_island_live_updates"
        const val SETTING_ALL_PROGRESS = "originceiler_island_all_progress"
        const val SETTING_FLASHLIGHT = "originceiler_island_flashlight"
        const val SETTING_LOCK_SCREEN_STATE = "originceiler_island_lock_screen_state"
        const val SETTING_CALLS = "originceiler_island_calls"
        const val SETTING_OTP = "originceiler_island_otp"
        const val SETTING_MESSAGES = "originceiler_island_messages"
        const val SETTING_HIDE_BANNER = "originceiler_island_hide_banner"
        const val SETTING_MSG_BG_COLOR = "originceiler_island_msg_bg_color"
        const val SETTING_MSG_TEXT_COLOR = "originceiler_island_msg_text_color"

        private const val CALL_TAG = "originceiler_island_call"
        private const val OTP_TAG = "originceiler_island_otp"
        private const val MSG_TAG = "originceiler_island_msg"
        private const val FLASHLIGHT_TAG = "originceiler_island_flashlight"
        private const val LOCK_TAG = "originceiler_island_lock_state"
        private const val MSG_TIMEOUT = 9_000L
        private const val OTP_TIMEOUT = 60_000L

        private const val PLUGIN_LISTENER_CLASS = "com.vivo.systemuiplugin.systemui.statusbar.notification.PluginNotificationListenerImpl"
        private const val LIVE_POLICY_CLASS = "com.vivo.systemuiplugin.superx.notification.ongoing.SuperXOnGoingNotificationPolicy"
        private const val DYNAMIC_CAPSULE_CLASS = "com.vivo.island.view.DynamicCapsuleContainer"
        private const val CONTAINER_ANIMATOR_CLASS = "com.vivo.island.animation.ContainerAnimatorCommon"
        private const val LEFT_TEMPLATE_CLASS = "com.vivo.island.template.AtomMainIslandLeftTemplate"
        private const val SIDE_TEMPLATE_CLASS = "com.vivo.island.template.AtomSideIslandTemplate"
        private const val ISLAND_SERVICE_PROXY_CLASS = "com.vivo.systemuiplugin.systemui.islands.IslandServiceProxy"
        private const val CAPSULE_CONTENT_CLASS = "com.vivo.island.view.CapsuleContentView"
        private const val FLASHLIGHT_TITLE = "手电筒"
        private const val FLASHLIGHT_NOTIFICATION_ID = 0x4f49
        private const val ACTION_FLASHLIGHT_OFF = "com.android.systemui.action.ORIGINCEILER_ISLAND_FLASHLIGHT_OFF"
        private const val LOCK_NOTIFICATION_ID = 0x4f4c

        private val overseasHooked = AtomicBoolean(false)
        private val classLoaderHooked = AtomicBoolean(false)
        private val colorObserverInstalled = AtomicBoolean(false)
        @Volatile private var cachedMsgBgColor = MessageIslandColors.AUTO
        @Volatile private var cachedMsgTextColor = MessageIslandColors.AUTO

        private val hookedLoaders = Collections.synchronizedMap(WeakHashMap<ClassLoader, Boolean>())
        private val hookedDispatchClasses = Collections.synchronizedMap(WeakHashMap<Class<*>, Boolean>())
        private val hookedRowClasses = Collections.synchronizedMap(WeakHashMap<Class<*>, Boolean>())
        private val hookedIslandProxyClasses = Collections.synchronizedMap(WeakHashMap<Class<*>, Boolean>())
        private val hookedFlashlightContentClasses = Collections.synchronizedMap(WeakHashMap<Class<*>, Boolean>())
        private val hookedAnimatorClasses = Collections.synchronizedMap(WeakHashMap<Class<*>, Boolean>())
        private val hookedContainerDrawClasses = Collections.synchronizedMap(WeakHashMap<Class<*>, Boolean>())
        private val hookedTemplateClasses = Collections.synchronizedMap(WeakHashMap<Class<*>, Boolean>())
        private val flashlightCallbacks = Collections.synchronizedMap(WeakHashMap<ClassLoader, CameraManager.TorchCallback>())
        private val flashlightOffReceiverRegistered = AtomicBoolean(false)
        private val lockVisibilityHooked = AtomicBoolean(false)
        private val headsUpHooked = AtomicBoolean(false)

        private val HEADS_UP_PROVIDERS = arrayOf(
            "com.android.systemui.statusbar.phone.NotificationInterruptStateProviderImpl",
            "com.android.systemui.statusbar.notification.interruption.NotificationInterruptStateProviderImpl"
        )
        private val HEADS_UP_MANAGERS = arrayOf(
            "com.android.systemui.statusbar.notification.headsup.HeadsUpManager",
            "com.android.systemui.statusbar.notification.headsup.HeadsUpManagerImpl",
            "com.android.systemui.statusbar.phone.HeadsUpManager",
            "com.android.systemui.statusbar.phone.HeadsUpManagerPhone"
        )
        private val HEADS_UP_METHODS = arrayOf("addNotification", "showNotification")

        private val lockIslandActive = AtomicBoolean(false)
        private val convertedProgressKeys = Collections.synchronizedSet(mutableSetOf<String>())
        private val convertedProgressOperation = ThreadLocal<Int>()
        private val mainHandler = Handler(Looper.getMainLooper())
        private val cardSources = ConcurrentHashMap<String, SourceCard>()

        // 保存被消息胶囊染色前的原始颜色，以便视图复用到计时器/进度/音乐胶囊时无损还原
        private class TrackedCapsule(
            var animator: Any? = null,
            var animatorPaints: List<Field> = emptyList(),
            var containerPaints: List<Field> = emptyList()
        )

        private val trackedContainers = Collections.synchronizedMap(WeakHashMap<View, TrackedCapsule>())
        private val originalPaintColors = Collections.synchronizedMap(WeakHashMap<Paint, Int>())
        private val originalTextColors = Collections.synchronizedMap(WeakHashMap<TextView, Int>())
        private val tintedCollapsedIcons = Collections.synchronizedMap(WeakHashMap<ImageView, Boolean>())

        private class SourceCard(val tag: String, val title: String, val syntheticKey: String, val signature: String)

        private fun ensureColorSettingsObserver(context: Context) {
            if (!colorObserverInstalled.compareAndSet(false, true)) return
            runCatching {
                val resolver = (context.applicationContext ?: context).contentResolver
                val observer = object : ContentObserver(mainHandler) {
                    override fun onChange(selfChange: Boolean, uri: Uri?) {
                        val key = uri?.lastPathSegment ?: return
                        if (!key.startsWith("originceiler_island_")) return
                        refreshCachedMessageColors(context)
                        refreshTrackedCapsuleContainers()
                    }
                }
                resolver.registerContentObserver(Settings.Global.CONTENT_URI, true, observer)
                refreshCachedMessageColors(context)
            }.onFailure { colorObserverInstalled.set(false) }
        }

        private fun refreshCachedMessageColors(context: Context) {
            val resolver = (context.applicationContext ?: context).contentResolver
            cachedMsgBgColor = MessageIslandColors.readBgColor(resolver)
            cachedMsgTextColor = MessageIslandColors.readTextColor(resolver)
        }

        private fun trackCapsuleContainer(
            container: View,
            animator: Any? = null,
            animatorPaints: List<Field> = emptyList(),
            extraPaints: List<Field> = emptyList()
        ) {
            synchronized(trackedContainers) {
                val entry = trackedContainers.getOrPut(container) { TrackedCapsule() }
                if (animator != null) {
                    entry.animator = animator
                    if (animatorPaints.isNotEmpty()) entry.animatorPaints = animatorPaints
                }
                if (extraPaints.isNotEmpty()) entry.containerPaints = extraPaints
            }
        }

        private fun refreshTrackedCapsuleContainers() {
            val containers = synchronized(trackedContainers) { trackedContainers.keys.toList() }
            containers.forEach { container ->
                container.post {
                    applyMessageAppearanceToContainer(container)
                    container.invalidate()
                }
            }
        }

        private fun findCapsuleRoot(view: View): View? {
            var current: View? = view
            var depth = 0
            while (current != null && depth < 12) {
                val simple = current.javaClass.simpleName
                if (simple == "DynamicCapsuleContainer" || simple == "CapsuleFrameLayout") return current
                current = current.parent as? View
                depth++
            }
            return null
        }

        private fun syncContainerPaints(container: View, directPaintFields: List<Field> = emptyList()) {
            val entry = synchronized(trackedContainers) { trackedContainers[container] }
            val customBg = cachedMsgBgColor
            val isMessage = IslandNotificationCards.containsMessageContent(container)
            val shouldTintBg = customBg != MessageIslandColors.AUTO && isMessage

            fun updatePaint(paint: Paint) {
                if (shouldTintBg) {
                    synchronized(originalPaintColors) {
                        if (!originalPaintColors.containsKey(paint)) {
                            originalPaintColors[paint] = paint.color
                        }
                    }
                    if (paint.color != customBg) paint.color = customBg
                } else {
                    val original = synchronized(originalPaintColors) { originalPaintColors.remove(paint) }
                    if (original != null) paint.color = original
                }
            }

            for (field in directPaintFields) {
                val paint = runCatching { field.get(container) as? Paint }.getOrNull() ?: continue
                if (paint.style != Paint.Style.STROKE) updatePaint(paint)
            }
            if (entry != null) {
                for (field in entry.containerPaints) {
                    val paint = runCatching { field.get(container) as? Paint }.getOrNull() ?: continue
                    if (paint.style != Paint.Style.STROKE) updatePaint(paint)
                }
                val anim = entry.animator
                if (anim != null) {
                    for (field in entry.animatorPaints) {
                        val paint = runCatching { field.get(anim) as? Paint }.getOrNull() ?: continue
                        if (paint.style != Paint.Style.STROKE) updatePaint(paint)
                    }
                }
            }
        }

        private fun applyMessageAppearanceToContainer(root: View) {
            if (!colorObserverInstalled.get()) {
                ensureColorSettingsObserver(root.context)
                refreshCachedMessageColors(root.context)
            }
            val isMessage = IslandNotificationCards.containsMessageContent(root)
            val resolved = MessageIslandColors.resolve(0xCC000000.toInt(), cachedMsgBgColor, cachedMsgTextColor)
            val targetTextColor = if (isMessage) resolved.capsuleTextColor else MessageIslandColors.AUTO

            syncContainerPaints(root)
            applyCollapsedChildColors(root, isMessage, targetTextColor)
            root.invalidate()
        }

        private fun applyCollapsedChildColors(view: View, isMessage: Boolean, capsuleTextColor: Int) {
            // 展开态自定义卡片自身维护完整配色（包含应用全彩图标），此处只处理收起态原生模板视图
            if (view is MessageIslandView) {
                view.updateColors()
                return
            }
            if (view is CallIslandView || view is OtpIslandView || view is FlashlightIslandControlView) return

            val entryName = runCatching {
                if (view.id != View.NO_ID && view.id != 0) view.resources.getResourceEntryName(view.id) else null
            }.getOrNull()
            if (entryName == "cap_expanded" && view is ViewGroup) {
                for (i in 0 until view.childCount) {
                    val child = view.getChildAt(i)
                    if (child is MessageIslandView) child.updateColors()
                }
                return
            }

            if (view is TextView) {
                if (isMessage && capsuleTextColor != MessageIslandColors.AUTO) {
                    synchronized(originalTextColors) {
                        if (!originalTextColors.containsKey(view)) {
                            originalTextColors[view] = view.currentTextColor
                        }
                    }
                    if (view.currentTextColor != capsuleTextColor) {
                        view.setTextColor(capsuleTextColor)
                    }
                } else {
                    val orig = synchronized(originalTextColors) { originalTextColors.remove(view) }
                    if (orig != null) view.setTextColor(orig)
                }
            } else if (view is ImageView) {
                if (isMessage && capsuleTextColor != MessageIslandColors.AUTO) {
                    tintedCollapsedIcons[view] = true
                    view.imageTintList = ColorStateList.valueOf(capsuleTextColor)
                } else if (tintedCollapsedIcons.remove(view) == true) {
                    view.imageTintList = null
                }
            }

            if (view is ViewGroup) {
                for (i in 0 until view.childCount) {
                    applyCollapsedChildColors(view.getChildAt(i), isMessage, capsuleTextColor)
                }
            }
        }

        private fun collectPaintFields(cls: Class<*>): List<Field> {
            val result = ArrayList<Field>()
            var c: Class<*>? = cls
            while (c != null && c != Any::class.java && !c.name.startsWith("android.view.")) {
                c.declaredFields.filter { Paint::class.java.isAssignableFrom(it.type) }.forEach { field ->
                    runCatching {
                        field.isAccessible = true
                        result += field
                    }
                }
                c = c.superclass
            }
            return result
        }

        private fun findFieldInHierarchy(cls: Class<*>, name: String): Field? {
            var c: Class<*>? = cls
            while (c != null && c != Any::class.java) {
                runCatching { return c.getDeclaredField(name).apply { isAccessible = true } }
                c = c.superclass
            }
            return null
        }

        private fun findMethodInHierarchy(cls: Class<*>, name: String, vararg params: Class<*>): Method? {
            var c: Class<*>? = cls
            while (c != null && c != Any::class.java) {
                runCatching { return c.getDeclaredMethod(name, *params).apply { isAccessible = true } }
                c = c.superclass
            }
            return null
        }

        private fun isProgressNotification(notification: Notification): Boolean {
            if (notification.category == Notification.CATEGORY_TRANSPORT || notification.extras.containsKey(Notification.EXTRA_MEDIA_SESSION)) return false
            if (notification.category == Notification.CATEGORY_MESSAGE ||
                notification.extras.containsKey(Notification.EXTRA_MESSAGES) ||
                notification.extras.containsKey(Notification.EXTRA_HISTORIC_MESSAGES)
            ) return false
            if (notification.actions.orEmpty().any { action ->
                    !action.remoteInputs.isNullOrEmpty() ||
                        action.semanticAction == Notification.Action.SEMANTIC_ACTION_REPLY ||
                        action.semanticAction == Notification.Action.SEMANTIC_ACTION_MARK_AS_READ
                }
            ) return false
            val template = notification.extras.getString(Notification.EXTRA_TEMPLATE).orEmpty()
            if (template.endsWith("\$ProgressStyle")) return true
            val hasProgress = notification.extras.containsKey(Notification.EXTRA_PROGRESS)
            val maximum = notification.extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
            val indeterminate = notification.extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
            return hasProgress && (maximum > 0 || indeterminate)
        }

        private fun isFinishedProgress(notification: Notification): Boolean {
            if (notification.extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)) return false
            val maximum = notification.extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
            val progress = notification.extras.getInt(Notification.EXTRA_PROGRESS, 0)
            return maximum > 0 && progress >= maximum
        }
    }
}
