package com.example.nlp

import com.example.data.model.ExpenseCategory

object ExpenseCategorizer {

    private val categoryKeywords: Map<ExpenseCategory, List<String>> = mapOf(
        ExpenseCategory.GROCERIES to listOf(
            "sugar", "milk", "bread", "rice", "flour", "wheat", "atta", "maida",
            "oil", "ghee", "butter", "cheese", "paneer", "curd", "yogurt", "egg", "eggs",
            "vegetable", "vegetables", "veggie", "veggies", "fruit", "fruits",
            "tomato", "tomatoes", "potato", "potatoes", "onion", "onions", "garlic", "ginger",
            "apple", "apples", "banana", "bananas", "orange", "mango", "grapes",
            "dal", "lentil", "lentils", "beans", "salt", "spice", "spices", "pepper",
            "turmeric", "tea leaves", "coffee beans", "honey", "jam", "cereal", "oats",
            "grocery", "groceries", "supermarket", "kirana", "mart", "chicken", "fish",
            "mutton", "meat", "pork", "tofu", "noodles", "pasta", "biscuit", "biscuits",
            "chips", "water bottle", "juice", "cornflakes", "detergent", "soap", "tissue",
        ),
        ExpenseCategory.FOOD_DINING to listOf(
            "lunch", "dinner", "breakfast", "brunch", "snack", "snacks", "meal",
            "coffee", "latte", "espresso", "cappuccino", "chai", "tea",
            "pizza", "burger", "sandwich", "biryani", "dosa", "idli", "samosa",
            "shawarma", "taco", "sushi", "ramen", "salad", "soup", "steak",
            "restaurant", "cafe", "bakery", "diner", "bistro", "canteen", "mess",
            "takeout", "delivery", "zomato", "swiggy", "ubereats", "doordash",
            "ice cream", "cake", "pastry", "donut", "dessert", "smoothie", "shake",
        ),
        ExpenseCategory.TRANSPORT to listOf(
            "uber", "ola", "lyft", "rapido", "cab", "taxi", "auto", "rickshaw",
            "bus", "train", "metro", "subway", "tram", "ferry", "flight", "ticket",
            "fuel", "petrol", "diesel", "gasoline", "cng", "ev charge", "charging",
            "parking", "toll", "fastag", "commute", "ride", "car wash", "service",
        ),
        ExpenseCategory.UTILITIES to listOf(
            "electricity", "electric", "power", "water bill", "internet", "wifi",
            "broadband", "fiber", "mobile", "phone", "recharge", "data pack", "sim",
            "bill", "utility", "utilities", "gas cylinder", "lpg", "rent", "maintenance",
            "cable", "dth", "heating", "trash", "sewage",
        ),
        ExpenseCategory.HEALTH to listOf(
            "medicine", "medicines", "meds", "pharmacy", "chemist", "medical",
            "doctor", "clinic", "hospital", "checkup", "consultation", "lab", "test",
            "tablet", "tablets", "pill", "pills", "syrup", "ointment", "bandage",
            "paracetamol", "ibuprofen", "antibiotic", "vitamin", "supplement",
            "dental", "dentist", "optician", "glasses", "gym", "fitness", "yoga",
        ),
        ExpenseCategory.SHOPPING to listOf(
            "shirt", "t-shirt", "tshirt", "jeans", "pants", "trousers", "dress",
            "shoes", "sneakers", "sandals", "socks", "jacket", "hoodie", "clothes",
            "clothing", "apparel", "amazon", "flipkart", "myntra", "ebay", "mall",
            "electronics", "charger", "cable", "headphones", "earbuds", "mouse",
            "keyboard", "phone case", "bag", "backpack", "wallet", "watch", "gift",
            "perfume", "cosmetics", "skincare", "shampoo", "toothpaste", "furniture",
        ),
        ExpenseCategory.ENTERTAINMENT to listOf(
            "movie", "movies", "cinema", "theater", "theatre", "imax",
            "netflix", "spotify", "prime", "disney", "youtube", "hbo", "subscription",
            "game", "games", "gaming", "steam", "playstation", "xbox",
            "concert", "show", "event", "museum", "zoo", "park", "bowling",
            "book", "books", "novel", "magazine", "comic",
        ),
    )

    fun categorize(itemOrTranscript: String): ExpenseCategory {
        val normalized = itemOrTranscript.lowercase().trim()
        if (normalized.isEmpty()) return ExpenseCategory.OTHER

        var bestCategory = ExpenseCategory.OTHER
        var bestScore = 0

        for ((category, keywords) in categoryKeywords) {
            var score = 0
            for (keyword in keywords) {
                if (normalized == keyword) {
                    score += 10
                } else if (Regex("\\b${Regex.escape(keyword)}\\b").containsMatchIn(normalized)) {
                    score += 5 + keyword.count { it == ' ' } * 2
                } else if (keyword.length >= 4 && normalized.contains(keyword)) {
                    score += 2
                }
            }
            if (score > bestScore) {
                bestScore = score
                bestCategory = category
            }
        }
        return bestCategory
    }
}
