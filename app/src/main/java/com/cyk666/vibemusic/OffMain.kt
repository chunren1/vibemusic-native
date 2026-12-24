package com.cyk666.vibemusic

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 把「取数 + JSON 解析」整段放到 Default 调度器执行，结束后自动切回调用方调度器。
 * 非 inline：内部可自由调用 private 成员；内部提前返回用 return@offMain。
 */
internal suspend fun <T> offMain(block: suspend () -> T): T =
    withContext(Dispatchers.Default) { block() }
