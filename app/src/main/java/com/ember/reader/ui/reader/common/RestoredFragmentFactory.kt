package com.ember.reader.ui.reader.common

import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentFactory

/**
 * Lets the activity come back after a rotation or another configuration change while a book is open.
 *
 * Android restores the reader's Readium navigator fragment before Compose has built the reader.
 * A navigator cannot be made without its publication, so restoring it with the default factory
 * crashes. This factory restores an empty fragment in its place, and [NavigatorContainer] swaps
 * it for a real navigator.
 */
class RestoredFragmentFactory : FragmentFactory() {
    override fun instantiate(classLoader: ClassLoader, className: String): Fragment = try {
        super.instantiate(classLoader, className)
    } catch (e: Fragment.InstantiationException) {
        Fragment()
    }
}
