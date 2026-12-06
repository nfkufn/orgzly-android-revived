package com.orgzly.android.ui.notes.book

import android.content.Context
import android.graphics.Typeface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.lifecycle.ViewModelProvider
import com.orgzly.BuildConfig
import com.orgzly.R
import com.orgzly.android.App
import com.orgzly.android.BookUtils
import com.orgzly.android.data.BookAfterword
import com.orgzly.android.data.DataRepository
import com.orgzly.android.db.entity.Book
import com.orgzly.android.prefs.AppPreferences
import com.orgzly.android.ui.CommonFragment
import com.orgzly.android.ui.main.SharedMainActivityViewModel
import com.orgzly.android.ui.showSnackbar
import com.orgzly.android.ui.util.KeyboardUtils
import com.orgzly.android.util.LogUtils
import com.orgzly.databinding.FragmentBookPrefaceBinding
import javax.inject.Inject

/**
 * Book's preface and settings.
 */
class BookPrefaceFragment : CommonFragment() {

    private lateinit var binding: FragmentBookPrefaceBinding

    private var isAfterword = false

    private var book: Book? = null

    @Inject
    lateinit var dataRepository: DataRepository

    private lateinit var sharedMainActivityViewModel: SharedMainActivityViewModel

    private lateinit var viewModel: BookPrefaceViewModel

    override fun onAttach(context: Context) {
        super.onAttach(context)

        App.appComponent.inject(this)

        if (BuildConfig.LOG_DEBUG) LogUtils.d(TAG, activity)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (BuildConfig.LOG_DEBUG) LogUtils.d(TAG, savedInstanceState)

        sharedMainActivityViewModel =
            ViewModelProvider(requireActivity())[SharedMainActivityViewModel::class.java]

        viewModel = ViewModelProvider(this)[BookPrefaceViewModel::class.java]
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        if (BuildConfig.LOG_DEBUG) LogUtils.d(TAG, savedInstanceState)

        binding = FragmentBookPrefaceBinding.inflate(inflater, container, false)

        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        if (AppPreferences.isFontMonospaced(context)) {
            binding.fragmentBookPrefaceContent.setTypeface(Typeface.MONOSPACE)
        }

        binding.fragmentBookPrefaceContent.setOnUserTextChangeListener { str ->
            binding.fragmentBookPrefaceContent.setSourceText(str)
        }

        val args = requireArguments()
        require(args.containsKey(ARG_BOOK_ID)) { "No book id passed" }
        isAfterword = args.getBoolean(ARG_AFTERWORD)
        book = dataRepository.getBook(args.getLong(ARG_BOOK_ID))
        val sections = BookAfterword.split(book?.preface)
        binding.fragmentBookPrefaceContent.setSourceText(
            if (isAfterword) sections.afterword else sections.preface
        )
        if (isAfterword) {
            val hint = getString(R.string.book_afterword_hint)
            view.findViewById<TextView>(R.id.fragment_book_preface_content_view).hint = hint
            view.findViewById<TextView>(R.id.fragment_book_preface_content_edit).hint = hint
        }

        topToolbarToDefault()

        viewModel.events.observeSingle(viewLifecycleOwner) { event ->
            when (event) {
                BookPrefaceEvent.PrefaceUpdated -> close()
            }
        }

        viewModel.errorEvent.observeSingle(viewLifecycleOwner) { error ->
            activity?.showSnackbar((error.cause ?: error).localizedMessage)
        }
    }

    private fun topToolbarToDefault() {
        binding.topToolbar.run {
            setNavigationOnClickListener {
                close()
            }

            setOnMenuItemClickListener { menuItem ->
                when (menuItem.itemId) {
                    R.id.delete -> {
                        save("")
                    }

                    R.id.done -> {
                        val source = binding.fragmentBookPrefaceContent.getSourceText()
                        save(source?.toString().orEmpty())
                    }

                }

                true
            }

            setOnClickListener {
                binding.fragmentBookPrefaceContainer.scrollTo(0, 0)
            }

            title = BookUtils.getFragmentTitleForBook(book)
            subtitle = getString(if (isAfterword) R.string.book_afterword else R.string.preface_in_book)
        }
    }

    override fun onPause() {
        super.onPause()

        sharedMainActivityViewModel.unlockDrawer()
    }

    override fun onResume() {
        super.onResume()

        if (BuildConfig.LOG_DEBUG) LogUtils.d(TAG)

        sharedMainActivityViewModel.setCurrentFragment(FRAGMENT_TAG)

        sharedMainActivityViewModel.lockDrawer()
    }

    private fun save(preface: String) {
        book?.let {
            viewModel.updatePreface(it.id, preface, isAfterword)
        }
    }

    private fun close() {
        parentFragmentManager.popBackStack()
        KeyboardUtils.closeSoftKeyboard(activity)
    }

    companion object {
        private val TAG = BookPrefaceFragment::class.java.name

        /** Name used for [android.app.FragmentManager].  */
        val FRAGMENT_TAG: String = BookPrefaceFragment::class.java.name

        private const val ARG_BOOK_ID = "book_id"
        private const val ARG_AFTERWORD = "afterword"

        fun getInstance(bookId: Long, isAfterword: Boolean): BookPrefaceFragment {
            val fragment = BookPrefaceFragment()

            /* Set arguments for a fragment. */
            val args = Bundle()
            args.putLong(ARG_BOOK_ID, bookId)
            args.putBoolean(ARG_AFTERWORD, isAfterword)
            fragment.arguments = args

            return fragment
        }
    }
}
