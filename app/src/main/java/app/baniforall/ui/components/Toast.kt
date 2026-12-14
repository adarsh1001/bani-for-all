package app.baniforall.ui.components

import android.content.Context
import android.widget.Toast

/** A short message at the bottom of the screen ("Bookmark removed", "Backup saved"). */
fun toast(context: Context, message: String) = Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
