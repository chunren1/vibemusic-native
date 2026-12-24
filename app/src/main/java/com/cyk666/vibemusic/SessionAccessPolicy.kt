@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.cyk666.vibemusic

/**
 * 会话控制器准入纯函数（2026-12-25 安全审查）。
 *
 * PlaybackService 在 manifest 中 exported=true（系统媒体控制需要绑定）。若不判身份，
 * 设备上任意第三方 App 都能连上会话播放/暂停/切歌，甚至发 CMD_NOTIF_FAV 改用户收藏。
 * 规则：本应用自身、系统媒体信任控制器放行；SystemUI 做兜底；其余拒绝。
 */
fun canConnectSessionController(
    controllerPackage: String?,
    appPackage: String,
    isTrusted: Boolean
): Boolean {
    if (isTrusted) return true
    if (controllerPackage.isNullOrBlank()) return false
    return controllerPackage == appPackage || controllerPackage == "com.android.systemui"
}

/**
 * 通知栏自定义按钮（♡ / 词）对应的命令必须对该控制器可用，
 * 否则 CommandButton 会被视为不可执行而在通知里被过滤掉。
 */
internal fun notifSessionConnectionResult(
    session: androidx.media3.session.MediaSession,
    base: androidx.media3.session.MediaSession.ConnectionResult
): androidx.media3.session.MediaSession.ConnectionResult = try {
    val cmds = base.availableSessionCommands.buildUpon()
        .add(androidx.media3.session.SessionCommand(CMD_NOTIF_FAV, android.os.Bundle.EMPTY))
        .add(androidx.media3.session.SessionCommand(CMD_NOTIF_LYRICS, android.os.Bundle.EMPTY))
        .build()
    androidx.media3.session.MediaSession.ConnectionResult.AcceptedResultBuilder(session)
        .setAvailableSessionCommands(cmds)
        .setAvailablePlayerCommands(base.availablePlayerCommands)
        .build()
} catch (_: Exception) {
    base
}
