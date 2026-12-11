package com.vikey.keyboard

import java.text.Normalizer

/** Từ điển gợi ý nhỏ + dữ liệu emoji. */
object Dict {
    private val words: List<String> = (
        "tôi,và,là,của,không,có,được,một,những,cho,trong,với,này,để,người,khi,đã,các,anh,chị,em,bạn," +
        "chúng,mình,rất,cũng,nhưng,nên,vì,nếu,thì,mà,ra,vào,lên,xuống,đi,đến,về,làm,nói,biết,thấy," +
        "muốn,cần,phải,sẽ,đang,vẫn,còn,hơn,nhiều,ít,tốt,xấu,đẹp,lớn,nhỏ,mới,cũ,hôm,nay,ngày,mai," +
        "qua,tuần,tháng,năm,giờ,phút,sáng,trưa,chiều,tối,đêm,xin,chào,cảm,ơn,lỗi,sao,gì,ai,đâu,nào," +
        "thế,vậy,nhé,nhỉ,ạ,dạ,vâng,ừ,rồi,chưa,xong,ngay,luôn,lại,thêm,nữa,hết,cả,mọi,từng,bao," +
        "nhiêu,tại,bởi,sau,trước,trên,dưới,ngoài,giữa,bên,cạnh,gần,xa,nhà,công,ty,việc,tiền,giá,xe," +
        "hàng,khách,bán,mua,gửi,nhận,gọi,nhắn,tin,điện,thoại,máy,tính,hẹn,gặp,chờ,đợi,giúp,hỏi,trả," +
        "lời,chúc,mừng,vui,buồn,yêu,thương,nhớ,học,sinh,con,bố,mẹ,ông,bà,vợ,chồng,gia,đình,hợp,đồng," +
        "báo,giao,thanh,toán,đặt,cọc,bảo,hành,liên,hệ,tải,xin chào,cảm ơn,xin lỗi,không sao," +
        "được không,bao nhiêu,như thế nào,tại sao,bây giờ,hôm nay,ngày mai,công ty,gia đình," +
        "điện thoại,máy tính,khách hàng,hợp đồng,báo giá,giao xe,thanh toán,đặt cọc,bảo hành," +
        "nhận xe,liên hệ,xe tải,chúc mừng,cảm ơn bạn,hẹn gặp lại,chúc ngủ ngon"
        ).split(",")

    val viWords: List<String> get() = words
    val enWords: List<String> get() = wordsEn

    private val marks = Regex("\\p{Mn}+")
    fun strip(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD)
            .replace(marks, "").replace('đ', 'd').replace('Đ', 'D')

    private val wordsEn: List<String> = (
        "the,be,to,of,and,a,in,that,have,I,it,for,not,on,with,he,as,you,do,at,this,but,his,by,from," +
        "they,we,say,her,she,or,an,will,my,one,all,would,there,their,what,so,up,out,if,about,who,get," +
        "which,go,me,when,make,can,like,time,no,just,him,know,take,people,into,year,your,good,some," +
        "could,them,see,other,than,then,now,look,only,come,its,over,think,also,back,after,use,two," +
        "how,our,work,first,well,way,even,new,want,because,any,these,give,day,most,us,is,are,was," +
        "were,been,has,had,did,does,don't,can't,won't,I'm,it's,I'll,thanks,thank you,please,hello," +
        "hi,hey,sorry,okay,yes,maybe,today,tomorrow,tonight,morning,night,meeting,call,message,send," +
        "phone,number,price,order,payment,delivery,customer,company,truck,vehicle,contract,quote," +
        "deposit,warranty,service,great,awesome,welcome,regards,best,love,home,house,family,friend," +
        "happy,birthday,congratulations,really,right,still,should,where,here,again,why,very,much," +
        "many,more,sure,need,help,find,tell,ask,try,feel,leave,keep,let,begin,show,hear,play,run," +
        "move,live,believe,bring,happen,write,pay,meet,include,continue,set,learn,change,lead," +
        "understand,watch,follow,stop,create,speak,read,allow,add,spend,open,walk,offer,remember," +
        "buy,wait,expect,build,stay,reach,see you,good morning,good night,how are you,let me know," +
        "no problem,of course,as soon as possible"
        ).split(",")

    fun completeEn(typed: String, n: Int) = complete(typed, n, wordsEn)

    fun complete(typed: String, n: Int, list: List<String> = words): List<String> {
        val t = typed.lowercase()
        val res = ArrayList<String>()
        for (w in list) {
            if (w != t && w.startsWith(t)) { res.add(w); if (res.size >= n) return res }
        }
        val ts = strip(t)
        for (w in list) {
            if (w != t && w !in res && strip(w).startsWith(ts)) { res.add(w); if (res.size >= n) break }
        }
        return res
    }

    fun next(sentenceStart: Boolean): List<String> =
        if (sentenceStart) listOf("Tôi", "Xin chào", "Cảm ơn") else listOf("là", "và", "của")

    fun nextEn(sentenceStart: Boolean): List<String> =
        if (sentenceStart) listOf("I", "The", "Thanks") else listOf("the", "and", "to")

    val catNames = listOf(
        "MẶT CƯỜI & CỬ CHỈ", "ĐỘNG VẬT & THIÊN NHIÊN", "ĐỒ ĂN & THỨC UỐNG", "HOẠT ĐỘNG",
        "DU LỊCH & ĐỊA ĐIỂM", "ĐỒ VẬT", "BIỂU TƯỢNG", "CỜ", "THƯỜNG DÙNG"
    )
    val catIcons = listOf("😀", "🐻", "🍔", "⚽", "🚗", "💡", "❤️", "🚩")

    private val base: List<List<String>> = listOf(
        ("😀 😃 😄 😁 😆 😅 😂 🤣 😊 😇 🙂 🙃 😉 😌 😍 🥰 😘 😗 😙 😚 😋 😛 😜 🤪 😝 🤑 🤗 🤭 🤫 🤔 " +
         "🤐 😐 😑 😶 😏 😒 🙄 😬 😮 😯 😲 😳 🥺 😢 😭 😤 😠 😡 🤬 😱 😨 😰 😥 😓 😴 😪 🤤 😷 🤒 🤕 " +
         "🤢 🤮 🥵 🥶 😎 🤓 🥳 😈 👿 💀 👻 👽 🤖 💩 👍 👎 👏 🙌 🙏 🤝 💪 👌 ✌️ 🤞 👋 🤙 👈 👉 👆 👇 " +
         "☝️ ✋ 👊 ✊").split(" "),
        ("🐶 🐱 🐭 🐹 🐰 🦊 🐻 🐼 🐨 🐯 🦁 🐮 🐷 🐸 🐵 🙈 🙉 🙊 🐔 🐧 🐦 🐤 🦆 🦅 🦉 🦇 🐺 🐗 🐴 🦄 " +
         "🐝 🐛 🦋 🐌 🐞 🐜 🐢 🐍 🦎 🐙 🦑 🦀 🐠 🐟 🐬 🐳 🐋 🦈 🐊 🐘 🦒 🐪 🐎 🐕 🐈 🌵 🌲 🌳 🌴 🌱 " +
         "🌿 ☘️ 🍀 🌺 🌸 🌼 🌻 🌹 🌷").split(" "),
        ("🍏 🍎 🍐 🍊 🍋 🍌 🍉 🍇 🍓 🍈 🍒 🍑 🍍 🥥 🥝 🍅 🍆 🥑 🥦 🥕 🌽 🥔 🍞 🥐 🧀 🍳 🥞 🥓 🍔 🍟 " +
         "🍕 🌭 🥪 🌮 🌯 🍜 🍝 🍣 🍤 🍙 🍚 🍛 🍦 🍰 🎂 🍩 🍪 🍫 🍬 🍭 ☕ 🍵 🍺 🍻 🥂 🍷 🥤 🍼").split(" "),
        ("⚽ 🏀 🏈 ⚾ 🎾 🏐 🏉 🎱 🏓 🏸 🥊 🥋 ⛳ 🎣 🎯 🎮 🎲 🎭 🎨 🎬 🎤 🎧 🎼 🎹 🥁 🎷 🎺 🎸 🎻 🏆 " +
         "🥇 🥈 🥉 🏅 🎉 🎊 🎁 🎈").split(" "),
        ("🚗 🚕 🚙 🚌 🚎 🚓 🚑 🚒 🚐 🚚 🚛 🚜 🏍️ 🚲 🛵 ✈️ 🚀 🚁 ⛵ 🚤 🚢 🚂 🚆 🚇 🚉 🏠 🏡 🏢 🏥 " +
         "🏦 🏨 🏫 🏭 ⛪ 🌅 🌄 🌇 🌃 🌉 🌈 ⛰️ 🏖️ 🗼 🗽 ⛽ 🚦 🚧").split(" "),
        ("⌚ 📱 💻 ⌨️ 🖥️ 🖨️ 📷 📹 📞 ☎️ 📺 📻 🔋 🔌 💡 🔦 💰 💵 💳 💎 🔧 🔨 ⚙️ 🔑 🔒 🔓 📦 📫 " +
         "📝 📄 📊 📈 📉 📅 📌 📎 ✂️ 📏 🔍 🕐 ⏰ ⏳ 🔔 🛒").split(" "),
        ("❤️ 🧡 💛 💚 💙 💜 🖤 💔 ❣️ 💕 💞 💓 💗 💖 💘 💝 ✨ ⭐ 🌟 💫 ⚡ 🔥 💥 💯 ✅ ❌ ❓ ❗ ⚠️ ⛔ " +
         "🚫 ➕ ➖ ✔️ ➡️ ⬅️ ⬆️ ⬇️ 🔄 ♻️ 💬 💭 🔴 🔵 ⚪ ⚫").split(" ")
    )

    private fun cp(vararg c: Int): String {
        val sb = StringBuilder()
        for (x in c) sb.appendCodePoint(x)
        return sb.toString()
    }

    // Emoji 17.0 (Unicode 17, 9/2025): chỉ hiện khi máy hoặc gói emoji đang chọn vẽ được.
    private val dancers: List<String> =
        listOf(cp(0x1F9D1, 0x200D, 0x1FA70)) + (0x1F3FB..0x1F3FF).map { cp(0x1F9D1, it, 0x200D, 0x1FA70) }

    private val extra17: List<List<String>> = listOf(
        listOf(cp(0x1FAEA), cp(0x1FAEF)),   // mặt méo, đám mây ẩu đả
        listOf(cp(0x1FACD), cp(0x1FAC8)),   // cá voi sát thủ, sinh vật lông lá
        emptyList(),
        dancers,                            // diễn viên ba lê
        listOf(cp(0x1F6D8)),                // lở đất
        listOf(cp(0x1FA8A), cp(0x1FA8E)),   // kèn trombone, rương kho báu
        emptyList()
    )

    val emoji: List<List<String>> = base.mapIndexed { i, l -> l + extra17[i] }
    @Volatile private var all: List<List<String>>? = null

    /** Bộ emoji đầy đủ (kể cả cờ các nước) từ assets/dict/emoji_all.txt, mỗi dòng một nhóm; lỗi thì dùng danh sách rút gọn. */
    fun emojiAll(ctx: android.content.Context): List<List<String>> {
        all?.let { return it }
        val res = try {
            val lines = ctx.assets.open("dict/emoji_all.txt").bufferedReader(Charsets.UTF_8).readLines()
            val l = lines.take(8).map { ln -> ln.split(" ").filter { it.isNotEmpty() } }
            if (l.size == 8) l.mapIndexed { i, c -> if (i < extra17.size) c + extra17[i] else c } else null
        } catch (e: Exception) { null } ?: (emoji + listOf(emptyList()))
        all = res
        return res
    }

    val new17: Set<String> = extra17.flatten().toSet()
}
