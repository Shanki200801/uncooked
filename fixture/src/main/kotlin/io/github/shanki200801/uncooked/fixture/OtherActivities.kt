package io.github.shanki200801.uncooked.fixture

import android.app.Activity
import android.app.PictureInPictureParams
import android.os.Bundle
import android.util.Log

/** A screen of the same app with none of the ids the rules look for. */
class OverActivity : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        setContentView(label("Fixture: another screen"))
        Log.i(TAG, "$packageName screen=over")
    }
}

/** Goes straight into picture-in-picture, to float over whatever is in front. */
class PipActivity : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        setContentView(label("Fixture PiP"))
    }

    override fun onResume() {
        super.onResume()
        window.decorView.post {
            val ok = enterPictureInPictureMode(PictureInPictureParams.Builder().build())
            Log.i(TAG, "$packageName pip=$ok")
        }
    }
}
