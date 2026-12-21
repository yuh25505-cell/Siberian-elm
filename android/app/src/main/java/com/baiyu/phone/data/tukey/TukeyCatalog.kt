package com.baiyu.phone.data.tukey

const val TUKEY_DEFAULT_ICON = "https://i.postimg.cc/y88P16yW/default-icon.png"
const val TUKEY_DEFAULT_AVATAR = "https://i.postimg.cc/PxZrFFFL/o-o-1.jpg"

/** 记账自带的账户大类、类型、收支分类及图标（和网页版一致）。 */
object TukeyCatalog {
    val kinds = listOf(
        TukeyKind(
            "普通账户", true, listOf(
                TukeyType("现金", "https://i.postimg.cc/Vs99GyjW/现金钞票.png"),
                TukeyType("储蓄卡", "https://i.postimg.cc/G3PP70kJ/储蓄卡.png"),
                TukeyType("微信钱包", "https://i.postimg.cc/FFbbWtjb/微信钱包.png"),
                TukeyType("支付宝", "https://i.postimg.cc/2jddcp4Q/支付宝.png"),
                TukeyType("其他", "https://i.postimg.cc/MZ00Pkyy/报销_已选中.png")
            )
        ),
        TukeyKind(
            "信用账户", false, listOf(
                TukeyType("信用卡", "https://i.postimg.cc/nVKKR8vq/信用卡.png"),
                TukeyType("花呗", "https://i.postimg.cc/kMNN1rxS/花呗.png"),
                TukeyType("白条", "https://i.postimg.cc/wx55fKhm/京东_白条.png"),
                TukeyType("其他", "https://i.postimg.cc/2jddcp4B/7.png")
            )
        ),
        TukeyKind(
            "投资理财", true, listOf(
                TukeyType("股票", "https://i.postimg.cc/sfPP6FpB/股票分析.pngg"),
                TukeyType("基金", "https://i.postimg.cc/44vvLCz7/基金点击.png"),
                TukeyType("其他", "https://i.postimg.cc/wx55fKh1/投资.png")
            )
        ),
        TukeyKind(
            "充值账户", true, listOf(
                TukeyType("饭卡", "https://i.postimg.cc/gcyyS9vn/饭卡2.png"),
                TukeyType("公交卡", "https://i.postimg.cc/G3PP70k9/公交卡.png"),
                TukeyType("其他", "https://i.postimg.cc/05GGWgpj/补卡.png")
            )
        ),
        TukeyKind(
            "其他账户", null, listOf(
                TukeyType("借入", "https://i.postimg.cc/7P11svgL/借入.png"),
                TukeyType("借出", "https://i.postimg.cc/dQRRHM8s/借出登记.png")
            )
        )
    )

    val expense = listOf(
        TukeyCategory("餐饮", "https://s3plus.meituan.net/opapisdk/op_ticket_1_5673241091_1763966898357_qdqqd_q6gypk.png"),
        TukeyCategory("购物", "https://static.eeo.cn/upload/images/20251124/286655c4437163e96279.png"),
        TukeyCategory("交通", "https://static.eeo.cn/upload/images/20251124/83e440191818e2208623.png"),
        TukeyCategory("娱乐", "https://zkaicc.huilan.com/aicc/api/aicc-file/miniofile/preViewPicture/aicc/qdqqd_1763967070965.png"),
        TukeyCategory("住房", "https://yfupload.hebccw.cn/images/08zygs/wqbs/2025/11/24/1763967177_wqbs.png"),
        TukeyCategory("医疗", "https://xiaoiwg.dongfeng-nissan.com.cn/aicc-workbench/res/download/default/temp/images/20251124/21f586446548ec0b99bdd1e7c08adec359069046.png"),
        TukeyCategory("其他", "https://image.uglycat.cc/yfneo8.png")
    )

    val income = listOf(
        TukeyCategory("工资", "https://image.uglycat.cc/abn2a9.png"),
        TukeyCategory("红包", "https://image.uglycat.cc/k4zlkz.png"),
        TukeyCategory("理财", "https://xiaoiwg.dongfeng-nissan.com.cn/aicc-workbench/res/download/default/temp/images/20251124/bb17bb33337885d0a579889b1cb8499d37a15de9.png"),
        TukeyCategory("其他", "https://image.uglycat.cc/3la2dz.png")
    )

    fun defaultConfig() = TukeyConfig(expense, income, kinds)
}
