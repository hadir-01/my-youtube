package org.schabi.newpipe.reactions

import android.app.Dialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.FragmentManager
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import org.schabi.newpipe.R
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.fragments.BackPressable
import org.schabi.newpipe.fragments.list.comments.CommentsFragmentContainer

/** The comments of a video in a pull-up panel, like the YouTube app does it. */
class CommentsSheet : BottomSheetDialogFragment() {

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog =
        object : BottomSheetDialog(requireContext(), theme) {
            @Deprecated("Deprecated in Java")
            override fun onBackPressed() {
                // backing out of a reply first goes back to the comment list
                val inner = childFragmentManager.findFragmentById(R.id.comments_sheet_container)
                if ((inner as? BackPressable)?.onBackPressed() == true) {
                    return
                }
                super.onBackPressed()
            }
        }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val root = inflater.inflate(R.layout.sheet_comments, container, false)
        root.layoutParams.height = (resources.displayMetrics.heightPixels * 0.78).toInt()
        return root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        view.findViewById<View>(R.id.comments_sheet_close).setOnClickListener { dismiss() }
        if (savedInstanceState == null) {
            val args = requireArguments()
            childFragmentManager.beginTransaction()
                .replace(
                    R.id.comments_sheet_container,
                    CommentsFragmentContainer.getInstance(
                        args.getInt(ARG_SERVICE), args.getString(ARG_URL),
                        args.getString(ARG_NAME)
                    )
                )
                .commit()
        }
    }

    override fun onStart() {
        super.onStart()
        (dialog as? BottomSheetDialog)?.behavior?.apply {
            state = BottomSheetBehavior.STATE_EXPANDED
            skipCollapsed = true
        }
    }

    companion object {
        private const val ARG_SERVICE = "service"
        private const val ARG_URL = "url"
        private const val ARG_NAME = "name"
        private const val TAG = "comments_sheet"

        fun show(fm: FragmentManager, info: StreamInfo) {
            if (fm.isStateSaved || fm.findFragmentByTag(TAG) != null) {
                return
            }
            CommentsSheet().apply {
                arguments = Bundle().apply {
                    putInt(ARG_SERVICE, info.serviceId)
                    putString(ARG_URL, info.originalUrl)
                    putString(ARG_NAME, info.name)
                }
            }.show(fm, TAG)
        }
    }
}
