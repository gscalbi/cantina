package ar.com.cfbc.cantina

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Typeface
import android.provider.Settings
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.format.DateFormat
import android.util.TypedValue
import android.widget.RemoteViews
import androidx.annotation.ArrayRes
import androidx.annotation.DrawableRes
import androidx.annotation.IntegerRes
import androidx.annotation.StringRes
import androidx.core.graphics.createBitmap
import ar.com.cfbc.cantina.core.data.notification.OrderNotice
import ar.com.cfbc.cantina.core.data.notification.OrderNoticeStatus
import ar.com.cfbc.cantina.core.data.notification.OrderNoticeStorage
import ar.com.cfbc.cantina.core.domain.SessionStorage
import java.util.Date
import kotlin.math.ceil
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

private object OrderNotificationSpec {
    const val CHANNEL = "order_updates"

    /** Cuánto queda a la vista el final. */
    val FinishedStay = 10.minutes

    /** Si se pierde el último mensaje, la notificación no queda fija para siempre. */
    val LongestStep = 4.hours

    const val PERCENT = 100
    const val TITLE_SP = 21f

    /** La letra del sistema agranda el título hasta acá: más grande no entra junto al dibujo. */
    const val TITLE_MAX_DP = 28f
    const val TITLE_LETTER_SPACING = -0.03f

    /** Lo que ocupan a los costados del título el dibujo, los márgenes y Android. */
    const val AROUND_TITLE_DP = 226f

    /** La letra del club está en los recursos de Compose del sistema visual, que en Android viajan como assets. */
    const val TITLE_FONT =
        "composeResources/ar.com.cfbc.cantina.core.designsystem.generated.resources/font/fraunces_semibold.ttf"
}

private val Steps = listOf(R.id.step_received, R.id.step_kitchen, R.id.step_ready, R.id.step_delivered)

/** Cómo se ve cada estado que se sigue. */
private enum class Scene(
    @StringRes val title: Int,
    @DrawableRes val still: Int,
    @ArrayRes val frames: Int,
    @IntegerRes val millis: Int,
) {
    RECEIVED(
        R.string.notification_received,
        R.drawable.notification_received_still,
        R.array.notification_received_frames,
        R.integer.notification_received_millis,
    ),
    COOKING(
        R.string.notification_in_kitchen,
        R.drawable.notification_cooking_still,
        R.array.notification_cooking_frames,
        R.integer.notification_cooking_millis,
    ),
    ON_THE_WAY(
        R.string.notification_on_the_way,
        R.drawable.notification_on_the_way_still,
        R.array.notification_on_the_way_frames,
        R.integer.notification_on_the_way_millis,
    ),
    READY_FOR_PICKUP(
        R.string.notification_ready_for_pickup,
        R.drawable.notification_ready_for_pickup_still,
        R.array.notification_ready_for_pickup_frames,
        R.integer.notification_ready_for_pickup_millis,
    ),
    DELIVERED(
        R.string.notification_delivered,
        R.drawable.notification_delivered_still,
        R.array.notification_delivered_frames,
        R.integer.notification_delivered_millis,
    ),
}

/** `null` si el pedido no siguió: en lugar del seguimiento queda un aviso común. */
private val OrderNoticeStatus.scene: Scene?
    get() =
        when (this) {
            OrderNoticeStatus.RECEIVED -> Scene.RECEIVED
            OrderNoticeStatus.IN_KITCHEN -> Scene.COOKING
            OrderNoticeStatus.ON_THE_WAY -> Scene.ON_THE_WAY
            OrderNoticeStatus.READY_FOR_PICKUP -> Scene.READY_FOR_PICKUP
            OrderNoticeStatus.DELIVERED -> Scene.DELIVERED
            OrderNoticeStatus.REJECTED, OrderNoticeStatus.EXPIRED -> null
        }

/**
 * Muestra los estados que llegaron y todavía no se vieron, si el teléfono lo deja: lo llaman cada mensaje y la app al
 * volver. Uno por vez, para que un estado viejo no tape a uno nuevo.
 */
internal fun Context.showPendingOrders(
    notices: OrderNoticeStorage,
    sessions: SessionStorage,
) {
    val manager = getSystemService(NotificationManager::class.java)
    val channel = manager.getNotificationChannel(OrderNotificationSpec.CHANNEL)
    if (!manager.areNotificationsEnabled() || channel.importance == NotificationManager.IMPORTANCE_NONE) return
    synchronized(notices) {
        for (notice in notices.pending()) {
            val left = notice.receivedAt + notice.status.stay.inWholeMilliseconds - System.currentTimeMillis()
            if (notice.session != sessions.session.value?.id || left <= 0) continue
            val tag = "order-${notice.orderId}"
            manager.notify(tag, 0, orderNotification(notice, tag, left))
            notices.markShown(notice)
            // La sesión se pudo cerrar en el medio, después de que se quitaran las que había.
            if (notice.session != sessions.session.value?.id) manager.cancel(tag, 0)
        }
    }
}

/** La única notificación de un pedido: cada estado reemplaza al anterior y se va sola en [left] milisegundos. */
private fun Context.orderNotification(
    notice: OrderNotice,
    tag: String,
    left: Long,
): Notification {
    val target =
        mapOf(NotificationExtras.ORDER_ID to "${notice.orderId}", NotificationExtras.AUDIENCE to "customer")
    val open = openOrder(tag, target)
    val builder =
        notice.status.scene?.let { liveNotification(notice, it, open) }
            ?: plainNotification(OrderNotificationSpec.CHANNEL, notice.title, notice.body, open)
    return builder.setTimeoutAfter(left).build()
}

/** Cuánto queda a la vista desde que llega. */
private val OrderNoticeStatus.stay: Duration
    get() = if (isFinal) OrderNotificationSpec.FinishedStay else OrderNotificationSpec.LongestStep

internal fun Context.plainNotification(
    channel: String,
    title: String?,
    body: String?,
    open: PendingIntent,
): Notification.Builder =
    Notification
        .Builder(this, channel)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentTitle(title)
        .setContentText(body)
        .setStyle(Notification.BigTextStyle().bigText(body))
        .setContentIntent(open)
        .setAutoCancel(true)

/** Abre la app con [data], lo mismo que recibe cuando el aviso lo muestra Firebase. */
internal fun Context.openOrder(
    tag: String,
    data: Map<String, String>,
): PendingIntent {
    val open = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
    data.forEach { (key, value) -> open.putExtra(key, value) }
    return PendingIntent.getActivity(
        this,
        tag.hashCode(),
        open,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

private fun Context.liveNotification(
    notice: OrderNotice,
    scene: Scene,
    open: PendingIntent,
): Notification.Builder {
    val title = getString(scene.title)
    val time = DateFormat.format("HH:mm", Date(notice.orderedAt))
    val detail = getString(R.string.notification_detail, notice.orderId, time)
    val isFinal = notice.status.isFinal
    val builder =
        Notification
            .Builder(this, OrderNotificationSpec.CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(getColor(R.color.notification_accent))
            .setContentTitle(title)
            .setContentText(detail)
            .setStyle(Notification.DecoratedCustomViewStyle())
            .setCustomContentView(smallView(scene, title, detail, notice.status.step))
            .setCustomBigContentView(largeView(scene, title, detail, notice.status.step))
            .setContentIntent(open)
            .setOngoing(!isFinal)
            .setAutoCancel(isFinal)
            // No tiene datos personales: se ve entera con el teléfono bloqueado.
            .setVisibility(Notification.VISIBILITY_PUBLIC)
    if (notice.status == OrderNoticeStatus.RECEIVED) {
        // Quien acaba de confirmar ya lo sabe: aparece sin sonar. En un grupo que solo suena por su resumen, calla.
        builder.setGroup("received").setGroupAlertBehavior(Notification.GROUP_ALERT_SUMMARY)
    }
    return builder
}

private fun Context.smallView(
    scene: Scene,
    title: String,
    detail: String,
    step: Int,
) = RemoteViews(packageName, R.layout.notification_order_small).apply {
    setImageViewResource(R.id.art, scene.still)
    setTextViewText(R.id.title, title)
    // El número no entra a la vista, pero con dos pedidos el lector de pantalla los tiene que distinguir.
    setContentDescription(R.id.title, "$title\n$detail")
    setStep(this@smallView, step)
}

private fun Context.largeView(
    scene: Scene,
    title: String,
    detail: String,
    step: Int,
) = RemoteViews(packageName, R.layout.notification_order_large).apply {
    val progress = (step + 1) * OrderNotificationSpec.PERCENT / Steps.size
    setProgressBar(R.id.ring, OrderNotificationSpec.PERCENT, progress, false)
    // Si Android reusa la vista del estado anterior, los cuadros nuevos no se suman a los viejos.
    removeAllViews(R.id.art)
    frames(scene).forEach { frame ->
        val view = RemoteViews(packageName, R.layout.notification_frame)
        view.setImageViewResource(R.id.frame, frame)
        addView(R.id.art, view)
    }
    setInt(R.id.art, "setFlipInterval", resources.getInteger(scene.millis))
    setImageViewBitmap(R.id.title, drawTitle(title))
    setInt(R.id.title, "setColorFilter", getColor(R.color.notification_title))
    setContentDescription(R.id.title, title)
    setTextViewText(R.id.detail, detail)
    setStep(this@largeView, step)
}

private fun RemoteViews.setStep(
    context: Context,
    current: Int,
) {
    Steps.forEachIndexed { step, view ->
        val drawable =
            when {
                step < current -> R.drawable.notification_step_done
                step == current -> R.drawable.notification_step_current
                else -> R.drawable.notification_step_pending
            }
        setImageViewResource(view, drawable)
    }
    setContentDescription(R.id.steps, context.getString(R.string.notification_step, current + 1, Steps.size))
}

/** Con las animaciones del teléfono apagadas queda un solo cuadro, quieto. */
private fun Context.frames(scene: Scene): List<Int> {
    if (Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f) {
        return listOf(scene.still)
    }
    val array = resources.obtainTypedArray(scene.frames)
    return List(array.length()) { array.getResourceId(it, 0) }.also { array.recycle() }
}

/** Solo la forma de las letras: ocupa la cuarta parte y deja lugar a los cuadros en los 5 MB que admite Android. */
private fun Context.drawTitle(title: String): Bitmap {
    val metrics = resources.displayMetrics
    val size = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, OrderNotificationSpec.TITLE_SP, metrics)
    val paint =
        TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.createFromAsset(assets, OrderNotificationSpec.TITLE_FONT)
            textSize = minOf(size, OrderNotificationSpec.TITLE_MAX_DP * metrics.density)
            letterSpacing = OrderNotificationSpec.TITLE_LETTER_SPACING
        }
    val narrowSide = minOf(metrics.widthPixels, metrics.heightPixels)
    val room = (narrowSide - OrderNotificationSpec.AROUND_TITLE_DP * metrics.density).toInt()
    val width = minOf(ceil(Layout.getDesiredWidth(title, paint)).toInt(), room)
    val text =
        StaticLayout.Builder
            .obtain(title, 0, title.length, paint, width)
            .setIncludePad(false)
            .build()
    return createBitmap(text.width, text.height, Bitmap.Config.ALPHA_8).also { text.draw(Canvas(it)) }
}
