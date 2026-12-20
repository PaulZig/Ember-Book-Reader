package com.ember.reader.ui.reader.common

import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentFactory
import org.readium.adapter.pdfium.navigator.PdfiumEngineProvider
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.navigator.pdf.PdfNavigatorFragment

/**
 * Lets the activity come back after a rotation or another configuration change while a book is open.
 *
 * Android restores the reader's Readium navigator fragment, and the page fragments inside it,
 * before Compose has built the reader. A navigator cannot be made without its publication, so
 * restoring it with the default factory crashes. Readium's dummy factories restore a navigator
 * with an empty publication instead, and [NavigatorContainer] then swaps it for a real one.
 */
class RestoredFragmentFactory : FragmentFactory() {
    private val epubDummy = EpubNavigatorFragment.createDummyFactory()
    private val pdfDummy = PdfNavigatorFragment.createDummyFactory(PdfiumEngineProvider())

    override fun instantiate(classLoader: ClassLoader, className: String): Fragment = when (className) {
        EpubNavigatorFragment::class.java.name -> epubDummy.instantiate(classLoader, className)
        PdfNavigatorFragment::class.java.name -> pdfDummy.instantiate(classLoader, className)
        else -> super.instantiate(classLoader, className)
    }
}
