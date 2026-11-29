package dev.pschmitt.augh

import android.content.Context
import io.sentry.Breadcrumb
import io.sentry.KeyValueCollectionBehavior
import io.sentry.Sentry
import io.sentry.SentryEvent
import io.sentry.android.core.SentryAndroid
import io.sentry.android.core.SentryAndroidOptions
import io.sentry.protocol.Message
import io.sentry.protocol.SentryStackTrace
import io.sentry.transport.ITransportGate

/** Starts reporting only while the saved user preference is enabled. */
object SentryReporting {
    const val PREFERENCE_KEY = "sendErrorReports"
    @Volatile private var reportingEnabled = false
    private var running = false

    @Synchronized
    fun apply(context: Context, enabled: Boolean) {
        reportingEnabled = enabled
        if (!enabled) {
            if (running) Sentry.close()
            running = false
            return
        }
        if (running) return
        SentryAndroid.init(context.applicationContext) { options -> configure(options) }
        running = true
    }

    private fun configure(options: SentryAndroidOptions) {
        options.dsn = BuildConfig.SENTRY_DSN
        options.environment = if (BuildConfig.DEBUG) "development" else "production"
        options.release = "augh@${BuildConfig.VERSION_NAME}+${BuildConfig.BUILD_COMMIT}"
        options.dist = BuildConfig.VERSION_CODE.toString()
        options.dataCollection.apply {
            userInfo = false
            cookies = KeyValueCollectionBehavior.off()
            urlQueryParams = KeyValueCollectionBehavior.off()
            httpBodies = emptySet()
            databaseQueryData = false
            filePaths = false
            httpHeaders.request = KeyValueCollectionBehavior.off()
            httpHeaders.response = KeyValueCollectionBehavior.off()
            graphql.document = false
            graphql.variables = false
        }
        options.isEnableNdk = false
        options.isEnableAutoSessionTracking = false
        options.isEnableUserInteractionBreadcrumbs = false
        options.isEnableActivityLifecycleBreadcrumbs = false
        options.isEnableAppComponentBreadcrumbs = false
        options.isEnableSystemEventBreadcrumbs = false
        options.isEnableNetworkEventBreadcrumbs = false
        options.isEnableAppLifecycleBreadcrumbs = false
        options.isAttachScreenshot = false
        options.isAttachViewHierarchy = false
        options.maxBreadcrumbs = 0
        options.tracesSampleRate = null
        options.profilesSampleRate = null
        options.shutdownTimeoutMillis = 0
        val networkGate = options.transportGate
        options.setTransportGate(ITransportGate { reportingEnabled && networkGate.isConnected })
        options.setBeforeBreadcrumb { _: Breadcrumb, _ -> null }
        options.setBeforeSend { event, _ ->
            if (reportingEnabled) SentryEventScrubber.scrub(event) else null
        }
    }
}

/**
 * Removes user supplied text and identifying context from crash events before they leave device.
 */
object SentryEventScrubber {
    fun scrub(event: SentryEvent): SentryEvent {
        event.user = null
        event.request = null
        event.serverName = null
        event.breadcrumbs = null
        event.unknown = null
        event.tags = emptyMap()
        event.setExtras(emptyMap())
        event.contexts.clear()
        event.message = Message().apply { message = "Application error" }
        event.exceptions?.forEach { exception ->
            exception.value = "[redacted]"
            exception.unknown = null
            exception.stacktrace?.scrubSensitiveData()
        }
        event.threads?.forEach { thread ->
            thread.name = null
            thread.unknown = null
            thread.stacktrace?.scrubSensitiveData()
        }
        return event
    }

    private fun SentryStackTrace.scrubSensitiveData() {
        registers = null
        unknown = null
        frames?.forEach { frame ->
            frame.vars = null
            frame.contextLine = null
            frame.preContext = null
            frame.postContext = null
            frame.unknown = null
        }
    }
}
