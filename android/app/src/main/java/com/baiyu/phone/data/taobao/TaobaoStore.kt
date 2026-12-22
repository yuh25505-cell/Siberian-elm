package com.baiyu.phone.data.taobao

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class Product(val id: String, val name: String, val price: Double, val image: String, val category: String)

data class CartItem(val productId: String, val quantity: Int)

/** 订单记下下单时的商品名、价格、图片，商品以后删掉订单也还在。 */
data class Order(val id: String, val name: String, val price: Double, val image: String, val quantity: Int, val timestamp: Long)

/** 钱包明细：amount 正数是收入，负数是支出。 */
data class Transaction(val id: String, val amount: Double, val description: String, val timestamp: Long)

data class Review(val author: String, val text: String)

/** 外卖美食。 */
data class Food(val id: String, val name: String, val price: Double, val image: String, val restaurant: String)

/** 外卖订单：recipientId 是送给哪个角色。 */
data class FoodOrder(val id: String, val name: String, val price: Double, val recipientId: String, val timestamp: Long)

/** 购物车代付请求：status 是 pending / paid / rejected，note 是对方附带说的话。 */
data class PayRequest(
    val id: String,
    val chatId: String,
    val total: Double,
    val items: List<CartItem>,
    val status: String = "pending",
    val note: String = "",
)

/** 娃娃机默认的娃娃图，和网页版一样。 */
val DEFAULT_DOLLS = listOf(
    "https://i.postimg.cc/3rCsgRTN/tkwwj2.png",
    "https://i.postimg.cc/yxB2MqFB/tkwwj.png",
    "https://i.postimg.cc/3xnr91QF/tkwwj12.png",
    "https://i.postimg.cc/8ztkw4gH/tkwwj11.png",
    "https://i.postimg.cc/dV4Qn6c9/tkwwj10.png",
    "https://i.postimg.cc/9MvHk9DZ/wwj6.png",
)

data class TaobaoState(
    val products: List<Product> = emptyList(),
    val cart: List<CartItem> = emptyList(),
    val orders: List<Order> = emptyList(),
    val transactions: List<Transaction> = emptyList(),
    /** 商品编号 → 买家评价。 */
    val reviews: Map<String, List<Review>> = emptyMap(),
    val foods: List<Food> = emptyList(),
    val foodOrders: List<FoodOrder> = emptyList(),
    /** 娃娃机图库；空的就用默认图。 */
    val dolls: List<String> = emptyList(),
    val requests: List<PayRequest> = emptyList(),
)

/** 桃宝的全部数据。备份时跟设置一起进出。全应用只用一份，用 get 取。 */
class TaobaoStore private constructor(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("taobao", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())
    val value: StateFlow<TaobaoState> = state

    fun saveProduct(p: Product) {
        val cur = state.value
        val list = if (cur.products.any { it.id == p.id }) cur.products.map { if (it.id == p.id) p else it } else cur.products + p
        save(cur.copy(products = list))
    }

    fun deleteProduct(id: String) = save(
        state.value.copy(
            products = state.value.products.filter { it.id != id },
            cart = state.value.cart.filter { it.productId != id },
            reviews = state.value.reviews - id,
        )
    )

    fun setReviews(id: String, list: List<Review>) {
        if (state.value.products.none { it.id == id }) return
        save(state.value.copy(reviews = state.value.reviews + (id to list)))
    }

    fun saveFood(f: Food) {
        val cur = state.value
        val list = if (cur.foods.any { it.id == f.id }) cur.foods.map { if (it.id == f.id) f else it } else cur.foods + f
        save(cur.copy(foods = list))
    }

    fun deleteFood(id: String) = save(state.value.copy(foods = state.value.foods.filter { it.id != id }))

    /** 钱已经扣好以后调用：记一张外卖订单和一笔支出。 */
    fun orderFood(f: Food, recipientId: String) {
        val cur = state.value
        val now = System.currentTimeMillis()
        val order = FoodOrder(UUID.randomUUID().toString(), f.name, f.price, recipientId, now)
        val record = Transaction(UUID.randomUUID().toString(), -f.price, "点外卖: “${f.name}”", now)
        save(cur.copy(foodOrders = listOf(order) + cur.foodOrders, transactions = listOf(record) + cur.transactions))
    }

    fun addToCart(id: String) {
        val cart = state.value.cart
        val next = if (cart.any { it.productId == id }) {
            cart.map { if (it.productId == id) it.copy(quantity = it.quantity + 1) else it }
        } else {
            cart + CartItem(id, 1)
        }
        save(state.value.copy(cart = next))
    }

    /** 数量减到 0 就从购物车拿掉。 */
    fun changeQuantity(id: String, change: Int) {
        val next = state.value.cart
            .map { if (it.productId == id) it.copy(quantity = it.quantity + change) else it }
            .filter { it.quantity > 0 }
        save(state.value.copy(cart = next))
    }

    fun removeFromCart(id: String) = save(state.value.copy(cart = state.value.cart.filter { it.productId != id }))

    fun cartTotal(): Double = state.value.cart.sumOf { item ->
        (state.value.products.firstOrNull { it.id == item.productId }?.price ?: 0.0) * item.quantity
    }

    /** 钱已经扣好以后调用：购物车变成订单，记一笔支出。 */
    fun checkout(total: Double) {
        val cur = state.value
        val now = System.currentTimeMillis()
        val bought = cur.cart.mapNotNull { item ->
            cur.products.firstOrNull { it.id == item.productId }?.let { it to item.quantity }
        }
        val orders = bought.mapIndexed { i, (p, n) ->
            Order(UUID.randomUUID().toString(), p.name, p.price, p.image, n, now + i)
        }
        val names = bought.map { "“${it.first.name}”" }
        val desc = "购买商品: " + if (names.size > 2) {
            names.take(2).joinToString("、") + " 等${names.size}件商品"
        } else {
            names.joinToString("、")
        }
        val record = Transaction(UUID.randomUUID().toString(), -total, desc, now)
        save(cur.copy(cart = emptyList(), orders = orders.reversed() + cur.orders, transactions = listOf(record) + cur.transactions))
    }

    /** 按现在的购物车记一个代付请求。 */
    fun addRequest(chatId: String): PayRequest {
        val r = PayRequest(UUID.randomUUID().toString(), chatId, cartTotal(), state.value.cart)
        save(state.value.copy(requests = state.value.requests + r))
        return r
    }

    /** 改代付请求的结果；变成 paid 时，请求里的商品变成订单并从购物车拿掉（钱由角色出，不记我的明细）。 */
    fun answerRequest(id: String, status: String, note: String) {
        val cur = state.value
        val r = cur.requests.firstOrNull { it.id == id && it.status == "pending" } ?: return
        val requests = cur.requests.map { if (it.id == id) it.copy(status = status, note = note) else it }
        if (status != "paid") {
            save(cur.copy(requests = requests))
            return
        }
        val now = System.currentTimeMillis()
        val orders = r.items.mapIndexedNotNull { i, item ->
            cur.products.firstOrNull { it.id == item.productId }?.let { p ->
                Order(UUID.randomUUID().toString(), p.name, p.price, p.image, item.quantity, now + i)
            }
        }
        val cart = cur.cart.mapNotNull { c ->
            val left = c.quantity - (r.items.firstOrNull { it.productId == c.productId }?.quantity ?: 0)
            if (left > 0) c.copy(quantity = left) else null
        }
        save(cur.copy(cart = cart, orders = orders.reversed() + cur.orders, requests = requests))
    }

    /** 记一笔钱包明细（余额另外改）。 */
    fun addRecord(amount: Double, description: String) {
        val record = Transaction(UUID.randomUUID().toString(), amount, description, System.currentTimeMillis())
        save(state.value.copy(transactions = listOf(record) + state.value.transactions))
    }

    fun deleteTransaction(id: String) = save(state.value.copy(transactions = state.value.transactions.filter { it.id != id }))

    fun addDolls(list: List<String>) = save(state.value.copy(dolls = state.value.dolls.ifEmpty { DEFAULT_DOLLS } + list))

    fun removeDoll(index: Int) = save(
        state.value.copy(dolls = state.value.dolls.ifEmpty { DEFAULT_DOLLS }.filterIndexed { i, _ -> i != index })
    )

    fun resetDolls() = save(state.value.copy(dolls = emptyList()))

    fun export(): JSONObject = encode(state.value)

    /** 导入备份覆盖：备份里没有就清空。 */
    fun restore(o: JSONObject?) = save(if (o == null) TaobaoState() else decode(o))

    private fun save(s: TaobaoState) {
        state.value = s
        prefs.edit().putString("data", encode(s).toString()).apply()
    }

    private fun read(): TaobaoState {
        val raw = prefs.getString("data", null) ?: return TaobaoState()
        return runCatching { decode(JSONObject(raw)) }.getOrDefault(TaobaoState())
    }

    private fun encode(s: TaobaoState): JSONObject {
        val products = s.products.map {
            JSONObject().put("id", it.id).put("name", it.name).put("price", it.price).put("image", it.image).put("category", it.category)
        }
        val cart = s.cart.map { JSONObject().put("productId", it.productId).put("quantity", it.quantity) }
        val orders = s.orders.map {
            JSONObject().put("id", it.id).put("name", it.name).put("price", it.price).put("image", it.image)
                .put("quantity", it.quantity).put("timestamp", it.timestamp)
        }
        val transactions = s.transactions.map {
            JSONObject().put("id", it.id).put("amount", it.amount).put("description", it.description).put("timestamp", it.timestamp)
        }
        val reviews = JSONObject()
        s.reviews.forEach { (id, list) ->
            reviews.put(id, JSONArray(list.map { JSONObject().put("author", it.author).put("text", it.text) }))
        }
        val foods = s.foods.map {
            JSONObject().put("id", it.id).put("name", it.name).put("price", it.price).put("image", it.image).put("restaurant", it.restaurant)
        }
        val foodOrders = s.foodOrders.map {
            JSONObject().put("id", it.id).put("name", it.name).put("price", it.price)
                .put("recipientId", it.recipientId).put("timestamp", it.timestamp)
        }
        val requests = s.requests.map { r ->
            JSONObject().put("id", r.id).put("chatId", r.chatId).put("total", r.total)
                .put("items", JSONArray(r.items.map { JSONObject().put("productId", it.productId).put("quantity", it.quantity) }))
                .put("status", r.status).put("note", r.note)
        }
        return JSONObject().put("products", JSONArray(products)).put("cart", JSONArray(cart))
            .put("orders", JSONArray(orders)).put("transactions", JSONArray(transactions)).put("reviews", reviews)
            .put("foods", JSONArray(foods)).put("foodOrders", JSONArray(foodOrders))
            .put("dolls", JSONArray(s.dolls)).put("requests", JSONArray(requests))
    }

    private fun decode(o: JSONObject) = TaobaoState(
        objects(o.optJSONArray("products")).map {
            Product(it.optString("id"), it.optString("name"), it.optDouble("price", 0.0), it.optString("image"), it.optString("category"))
        },
        objects(o.optJSONArray("cart")).map { CartItem(it.optString("productId"), it.optInt("quantity", 1)) },
        objects(o.optJSONArray("orders")).map {
            Order(
                it.optString("id"), it.optString("name"), it.optDouble("price", 0.0), it.optString("image"),
                it.optInt("quantity", 1), it.optLong("timestamp"),
            )
        },
        objects(o.optJSONArray("transactions")).map {
            Transaction(it.optString("id"), it.optDouble("amount", 0.0), it.optString("description"), it.optLong("timestamp"))
        },
        decodeReviews(o.optJSONObject("reviews")),
        objects(o.optJSONArray("foods")).map {
            Food(it.optString("id"), it.optString("name"), it.optDouble("price", 0.0), it.optString("image"), it.optString("restaurant"))
        },
        objects(o.optJSONArray("foodOrders")).map {
            FoodOrder(
                it.optString("id"), it.optString("name"), it.optDouble("price", 0.0),
                it.optString("recipientId"), it.optLong("timestamp"),
            )
        },
        strings(o.optJSONArray("dolls")),
        objects(o.optJSONArray("requests")).map { r ->
            PayRequest(
                r.optString("id"), r.optString("chatId"), r.optDouble("total", 0.0),
                objects(r.optJSONArray("items")).map { CartItem(it.optString("productId"), it.optInt("quantity", 1)) },
                r.optString("status", "pending"), r.optString("note"),
            )
        },
    )

    private fun decodeReviews(o: JSONObject?): Map<String, List<Review>> {
        if (o == null) return emptyMap()
        return o.keys().asSequence().associateWith { id ->
            objects(o.optJSONArray(id)).map { Review(it.optString("author"), it.optString("text")) }
        }
    }

    private fun objects(a: JSONArray?) = if (a == null) emptyList() else List(a.length()) { a.getJSONObject(it) }

    private fun strings(a: JSONArray?) = if (a == null) emptyList() else List(a.length()) { a.getString(it) }

    companion object {
        @Volatile
        private var instance: TaobaoStore? = null

        fun get(ctx: Context): TaobaoStore = instance ?: synchronized(this) {
            instance ?: TaobaoStore(ctx.applicationContext).also { instance = it }
        }
    }
}
