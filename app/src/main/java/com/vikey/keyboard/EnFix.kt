package com.vikey.keyboard

/**
 * Tự sửa các lỗi gõ nhầm tiếng Anh hay gặp (teh -> the, dont -> don't...).
 * Chỉ dùng danh sách chọn lọc gồm những chữ gần như chắc chắn là gõ sai, không đoán theo từ điển,
 * nên không biến chữ đúng thành chữ khác.
 */
object EnFix {
    private val map: Map<String, String> = (
        "teh=the hte=the adn=and nad=and taht=that thta=that waht=what wiht=with wtih=with " +
        "thier=their theyre=they're recieve=receive recieved=received reciever=receiver " +
        "seperate=separate definately=definitely definatly=definitely occured=occurred " +
        "occurence=occurrence untill=until becuase=because beacuse=because becasue=because " +
        "tommorow=tomorrow tomorow=tomorrow tommorrow=tomorrow wich=which whihc=which woudl=would " +
        "wouldnt=wouldn't couldnt=couldn't shouldnt=shouldn't dont=don't doesnt=doesn't " +
        "didnt=didn't isnt=isn't arent=aren't wasnt=wasn't werent=weren't havent=haven't " +
        "hasnt=hasn't hadnt=hadn't cant=can't wont=won't youre=you're thats=that's whats=what's " +
        "neccessary=necessary necesary=necessary accomodate=accommodate adress=address " +
        "goverment=government enviroment=environment freind=friend wierd=weird belive=believe " +
        "beleive=believe acheive=achieve realy=really realyl=really thnaks=thanks " +
        "abotu=about aobut=about jsut=just juts=just knwo=know konw=know liek=like mkae=make " +
        "amke=make ahve=have hvae=have yuo=you yoru=your oyu=you nto=not hwo=how whne=when " +
        "wehn=when tihs=this thsi=this peopel=people poeple=people diffrent=different " +
        "diferent=different arguement=argument calender=calendar collegue=colleague " +
        "embarass=embarrass existance=existence gaurd=guard happend=happened " +
        "immediatly=immediately independant=independent knowlege=knowledge libary=library " +
        "maintainance=maintenance noticable=noticeable occassion=occasion persistant=persistent " +
        "priviledge=privilege publically=publicly reccomend=recommend recomend=recommend " +
        "refered=referred relevent=relevant religous=religious succesful=successful " +
        "successfull=successful suprise=surprise tendancy=tendency truely=truly " +
        "unfortunatly=unfortunately writting=writing"
        ).split(" ").associate { it.substringBefore('=') to it.substringAfter('=') }

    /** Chữ này có nằm trong danh sách lỗi gõ hay gặp không (teh, recieve...). */
    fun isTypo(word: String): Boolean = map.containsKey(word.lowercase())

    /** Trả về chữ đã sửa (giữ kiểu viết hoa của chữ gõ), hoặc null nếu không cần sửa. */
    fun fix(word: String): String? {
        if (word.length < 3) return null
        val fixed = map[word.lowercase()] ?: return null
        return when {
            word.length > 1 && word.all { !it.isLetter() || it.isUpperCase() } -> fixed.uppercase()
            word[0].isUpperCase() -> fixed.replaceFirstChar { it.uppercaseChar() }
            else -> fixed
        }
    }
}
