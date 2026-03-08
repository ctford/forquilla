package com.forquilla

import android.os.Bundle
import android.text.method.LinkMovementMethod
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.pm.PackageInfoCompat
import com.google.android.material.button.MaterialButton

class AboutActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_about)

        val appNameTextView: TextView = findViewById(R.id.appNameTextView)
        val buildTextView: TextView = findViewById(R.id.buildTextView)
        val authorTextView: TextView = findViewById(R.id.authorTextView)
        val commitTextView: TextView = findViewById(R.id.commitTextView)
        val githubTextView: TextView = findViewById(R.id.githubTextView)
        val closeButton: MaterialButton = findViewById(R.id.closeButton)

        appNameTextView.text = getString(R.string.app_name)
        val packageInfo = packageManager.getPackageInfo(packageName, 0)
        val versionName = packageInfo.versionName ?: "?"
        val versionCode = PackageInfoCompat.getLongVersionCode(packageInfo)
        buildTextView.text = getString(
            R.string.about_build_value,
            versionName,
            versionCode
        )
        authorTextView.text = getString(R.string.about_author_value)
        commitTextView.text = getString(R.string.git_short_hash)
        githubTextView.text = getString(R.string.about_github_url)
        githubTextView.movementMethod = LinkMovementMethod.getInstance()
        closeButton.setOnClickListener { finish() }
    }
}
