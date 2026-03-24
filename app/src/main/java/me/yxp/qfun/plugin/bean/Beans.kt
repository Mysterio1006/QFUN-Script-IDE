package me.yxp.qfun.plugin.bean

import java.util.ArrayList
import java.util.HashMap

// 对应 API 中的 MsgData (消息对象)
data class MsgData(
    @JvmField val type: Int = 0,          // 聊天类型 (1:好友, 2:群, 100:陌生人)
    @JvmField val msgType: Int = 0,       // 消息类型
    @JvmField val peerUin: String = "",   // 群号或好友QQ
    @JvmField val peerUid: String = "",   // 群号或好友UID
    @JvmField val userUin: String = "",   // 发送者QQ
    @JvmField val userUid: String = "",   // 发送者UID
    @JvmField val time: Long = 0L,        // 发送时间戳
    @JvmField val msgId: Long = 0L,       // 消息ID
    @JvmField var msg: String = "",       // 文本内容
    @JvmField val path: String = "",      // 文件/语音/视频路径
    @JvmField val atList: List<String> = ArrayList(), // 艾特列表
    @JvmField val atMap: Map<String, String> = HashMap(), // 艾特映射
    @JvmField val data: Any? = null,      // 原始 MsgRecord
    @JvmField val contact: Any? = null    // 原始 Contact
)

// 对应 API 中的 FriendInfo (好友信息)
data class FriendInfo(
    @JvmField val uin: String = "",
    @JvmField val uid: String = "",
    @JvmField val name: String = "",
    @JvmField val remark: String = ""
)

// 对应 API 中的 GroupInfo (群信息)
data class GroupInfo(
    @JvmField val group: String = "",       // 群号
    @JvmField val groupName: String = "",   // 群名称
    @JvmField val groupOwner: String = "",  // 群主QQ
    @JvmField val groupInfo: Any? = null    // 原始 TroopInfo
)

// 对应 API 中的 MemberInfo (群成员信息)
data class MemberInfo(
    @JvmField val uin: String = "",
    @JvmField val uinName: String = "",     // 群名片/昵称
    @JvmField val uinLevel: Int = 0,        // 群等级
    @JvmField val joinGroupTime: Long = 0L, // 入群时间
    @JvmField val lastActiveTime: Long = 0L,// 最后发言时间
    @JvmField val role: String = "",        // 角色 (OWNER, ADMIN, MEMBER)
    @JvmField val memberInfo: Any? = null   // 原始 TroopMemberInfo
)

// 对应 API 中的 ForbidInfo (禁言信息)
data class ForbidInfo(
    @JvmField val user: String = "",        // 被禁言QQ
    @JvmField val userName: String = "",    // 昵称
    @JvmField val time: Long = 0L,          // 剩余时长(秒)
    @JvmField val endTime: Long = 0L        // 结束时间戳
)

// 脚本自身信息 (保持原样或根据需要扩展)
data class PluginInfo(
    val id: String = "",
    var name: String = "",
    var version: String = "",
    var author: String = "",
    val dirPath: String = ""
)