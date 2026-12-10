package com.example.receipttracker.ui.common

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.receipttracker.R
import com.example.receipttracker.domain.model.Category

/** The domain keeps only the enum; the words shown for it live in resources, so they can be translated. */
@get:StringRes
val Category.labelRes: Int
    get() = when (this) {
        Category.FOOD -> R.string.category_food
        Category.GROCERIES -> R.string.category_groceries
        Category.TRANSPORT -> R.string.category_transport
        Category.SHOPPING -> R.string.category_shopping
        Category.BILLS -> R.string.category_bills
        Category.OTHER -> R.string.category_other
    }

@Composable
fun Category.label(): String = stringResource(labelRes)
