package me.yxp.qfun.plugin.api

import android.app.Activity
import me.yxp.qfun.plugin.bean.*

/**
 * 对应 QFun 脚本 API 定义
 * 脚本中的 `this` 即为此类的实例（或具有相同方法的对象）
 */
@Suppress("unused", "UNUSED_PARAMETER")
class PluginMethod {

    // --- 一、消息相关方法 ---

    // 发送消息
    fun sendMsg(peerUin: String, msg: String, chatType: Int) {}
    fun sendMsg(contact: Any, msg: String) {}

    // 发送图片
    fun sendPic(peerUin: String, path: String, chatType: Int) {}
    fun sendPic(contact: Any, path: String) {}

    // 发送语音
    fun sendPtt(peerUin: String, path: String, chatType: Int) {}
    fun sendPtt(contact: Any, path: String) {}

    // 发送JSON卡片
    fun sendCard(peerUin: String, data: String, chatType: Int) {}
    fun sendCard(contact: Any, data: String) {}

    // 发送文件
    fun sendFile(peerUin: String, path: String, chatType: Int) {}
    fun sendFile(contact: Any, path: String) {}

    // 发送视频
    fun sendVideo(peerUin: String, path: String, chatType: Int) {}
    fun sendVideo(contact: Any, path: String) {}

    // 引用回复
    fun sendReplyMsg(peerUin: String, replyMsgId: Long, msg: String, chatType: Int) {}
    fun sendReplyMsg(contact: Any, replyMsgId: Long, msg: String) {}

    // 撤回消息
    fun recallMsg(chatType: Int, peerUin: String, msgId: Long) {}
    fun recallMsg(contact: Any, msgId: Long) {}

    // 拍一拍
    fun sendPai(toUin: String, peerUin: String, chatType: Int) {}


    // --- 二、好友相关方法 ---

    fun getAllFriend(): List<FriendInfo> = ArrayList()
    fun isFriend(uin: String): Boolean = false
    fun sendZan(uin: String, num: Int) {}
    fun getUidFromUin(uin: String): String = ""
    fun getUinFromUid(uid: String): String = ""


    // --- 三、群管理与信息获取 ---

    fun getGroupList(): List<GroupInfo> = ArrayList()
    fun getGroupMemberList(troopUin: String): List<MemberInfo> = ArrayList()
    fun getProhibitList(troopUin: String): List<ForbidInfo> = ArrayList()
    fun getGroupInfo(troopUin: String): Any? = null // 返回 TroopInfo 原始对象
    fun getMemberInfo(troopUin: String, uin: String): MemberInfo? = null

    // 禁言
    fun shutUp(troopUin: String, uin: String, time: Long) {}
    fun shutUpAll(troopUin: String, enable: Boolean) {}
    fun isShutUp(troopUin: String): Boolean = false

    // 群成员管理
    fun kickGroup(troopUin: String, uin: String, block: Boolean) {}
    fun setGroupAdmin(troopUin: String, uin: String, enable: Boolean) {}
    fun setGroupMemberTitle(troopUin: String, uin: String, title: String) {}
    fun changeMemberName(troopUin: String, uin: String, name: String) {}


    // --- 四、Cookie & Token 方法 ---

    fun getSkey(): String = ""
    fun getRealSkey(): String = ""
    fun getPskey(domain: String): String = ""
    fun getPt4Token(domain: String): String = ""
    fun getStweb(): String = ""
    fun getGTK(domain: String): String = ""
    fun getGroupRKey(): String = ""
    fun getFriendRKey(): String = ""
    fun getBkn(key: String): Long = 0L


    // --- 五、数据存储方法 ---

    fun putString(configName: String, key: String, value: String) {}
    fun putInt(configName: String, key: String, value: Int) {}
    fun putBoolean(configName: String, key: String, value: Boolean) {}
    fun putLong(configName: String, key: String, value: Long) {}

    fun getString(configName: String, key: String, defaultValue: String): String = ""
    fun getInt(configName: String, key: String, defaultValue: Int): Int = 0
    fun getBoolean(configName: String, key: String, defaultValue: Boolean): Boolean = false
    fun getLong(configName: String, key: String, defaultValue: Long): Long = 0L


    // --- 七、菜单功能 ---

    fun addItem(name: String, callback: String) {}
    fun addMenuItem(name: String, callback: String) {}
    fun addMenuItem(name: String, callback: String, msgTypes: IntArray) {}


    // --- 八、其他辅助方法 ---

    fun log(msg: String) {}
    fun log(fileName: String, msg: String) {}
    fun toast(msg: Any?) {}
    fun qqToast(icon: Int, msg: Any?) {}

    fun loadJava(path: String) {}
    fun loadJar(path: String) {}

    fun getNowActivity(): Activity? = null
}