package androidx.core.content.res

import android.content.Context
import android.graphics.Typeface

object ResourcesCompat { fun getFont(c: Context, id: Int): Typeface? = Typeface.daLetra(id) }
