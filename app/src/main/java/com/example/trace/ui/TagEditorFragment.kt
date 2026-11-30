package com.example.trace.ui

import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import coil3.load
import com.example.trace.R
import com.example.trace.data.local.AppDatabase
import com.example.trace.data.local.FileStorageManager
import com.example.trace.data.model.TagModel
import com.example.trace.ui.viewmodel.TagEditorViewModel
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File

class TagEditorFragment : Fragment(R.layout.fragment_tag_editor) {

    private val viewModel: TagEditorViewModel by viewModels()
    private var editTagId: Long? = null
    private var selectedIconUri: String? = null
    private lateinit var fileStorageManager: FileStorageManager

    private lateinit var etName: EditText
    private lateinit var ivTagIcon: ImageView

    // Текущие (редактируемые) списки
    private val pendingParents = mutableListOf<TagModel>()
    private val pendingChildren = mutableListOf<TagModel>()

    // Изначальные списки (для сравнения)
    private val initialParents = mutableListOf<TagModel>()
    private val initialChildren = mutableListOf<TagModel>()

    private var initialName: String = ""
    private var initialIconUri: String? = null

    private val pickImageLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let {
            val (localPath, _) = fileStorageManager.saveFileToInternalStorage(it, "image/*")
            if (localPath != null) {
                selectedIconUri = localPath
                ivTagIcon.load(File(localPath))
                ivTagIcon.clearColorFilter()
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        fileStorageManager = FileStorageManager(requireContext())

        etName = view.findViewById(R.id.etName)
        val btnSave = view.findViewById<Button>(R.id.btnSave)
        val btnCancel = view.findViewById<Button>(R.id.btnCancel)
        val btnClose = view.findViewById<ImageButton>(R.id.btnClose)
        val btnDelete = view.findViewById<Button>(R.id.btnDelete)
        val tvTitle = view.findViewById<TextView>(R.id.tvEditorTitle)
        val btnAddParent = view.findViewById<ImageButton>(R.id.btnAddParent)
        val btnAddChild = view.findViewById<ImageButton>(R.id.btnAddChild)
        val chipGroupParents = view.findViewById<ChipGroup>(R.id.chipGroupParents)
        val chipGroupChildren = view.findViewById<ChipGroup>(R.id.chipGroupChildren)
        ivTagIcon = view.findViewById(R.id.ivTagIcon)

        ivTagIcon.setOnClickListener {
            pickImageLauncher.launch("image/*")
        }

        editTagId = arguments?.getLong("editTagId", -1L)?.takeIf { it != -1L }

        if (editTagId != null) {
            tvTitle.text = "Редактирование тега"
            btnDelete.visibility = View.VISIBLE
            viewModel.loadTag(editTagId!!)
        } else {
            tvTitle.text = "Новый тег"
            btnDelete.visibility = View.GONE
        }

        // Загрузка данных
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.currentTag.collect { tag ->
                    if (tag != null) {
                        etName.setText(tag.name)
                        if (!tag.iconUri.isNullOrBlank()) {
                            selectedIconUri = tag.iconUri
                            ivTagIcon.load(File(tag.iconUri))
                            ivTagIcon.clearColorFilter()
                        }
                        initialName = tag.name
                        initialIconUri = tag.iconUri
                    }
                }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.parents.collect { parents ->
                    pendingParents.clear()
                    pendingParents.addAll(parents)
                    initialParents.clear()
                    initialParents.addAll(parents) // Сохраняем изначальное состояние
                    updateParentsUI(chipGroupParents)
                }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.children.collect { children ->
                    pendingChildren.clear()
                    pendingChildren.addAll(children)
                    initialChildren.clear()
                    initialChildren.addAll(children) // Сохраняем изначальное состояние
                    updateChildrenUI(chipGroupChildren)
                }
            }
        }

        // Обработчики кнопок
        btnAddParent.setOnClickListener {
            if (editTagId == null) {
                Toast.makeText(requireContext(), "Сначала сохраните тег", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            showTagSelectionDialog(isForParent = true)
        }

        btnAddChild.setOnClickListener {
            if (editTagId == null) {
                Toast.makeText(requireContext(), "Сначала сохраните тег", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            showTagSelectionDialog(isForParent = false)
        }

        // СОХРАНЕНИЕ
        btnSave.setOnClickListener {
            val name = etName.text.toString().trim()
            if (name.isEmpty()) {
                etName.error = "Введите название тега"
                return@setOnClickListener
            }

            viewModel.saveTagWithRelations(
                tagId = editTagId,
                name = name,
                iconUri = selectedIconUri,
                parentIds = pendingParents.map { it.id },
                childIds = pendingChildren.map { it.id }
            )
        }

        // ... (подписки на saveSuccess, errorEvent, deleteSuccess)
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.saveSuccess.collect {
                    Toast.makeText(requireContext(), "Тег сохранен", Toast.LENGTH_SHORT).show()
                    findNavController().navigateUp()
                }
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.errorEvent.collect { msg ->
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show()
                }
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.deleteSuccess.collect {
                    Toast.makeText(requireContext(), "Тег удален", Toast.LENGTH_SHORT).show()
                    findNavController().navigateUp()
                }
            }
        }

        btnDelete.setOnClickListener {
            AlertDialog.Builder(requireContext())
                .setTitle("Удалить тег?")
                .setMessage("Вы уверены? Все связи с этим тегом также будут удалены.")
                .setPositiveButton("Удалить") { _, _ -> editTagId?.let { viewModel.deleteTag(it) } }
                .setNegativeButton("Отмена", null)
                .show()
        }

        // ОТМЕНА
        val cancelAction = {
            if (hasUnsavedChanges()) {
                AlertDialog.Builder(requireContext())
                    .setTitle("Отменить изменения?")
                    .setMessage("Вы уверены, что хотите выйти без сохранения?")
                    .setPositiveButton("Да") { _, _ -> findNavController().navigateUp() }
                    .setNegativeButton("Нет", null)
                    .show()
            } else {
                findNavController().navigateUp()
            }
        }
        btnCancel.setOnClickListener { cancelAction() }
        btnClose.setOnClickListener { cancelAction() }
    }

    // ПРАВИЛЬНАЯ ПРОВЕРКА ИЗМЕНЕНИЙ
    private fun hasUnsavedChanges(): Boolean {
        val currentName = etName.text.toString()

        // Сравниваем текущие списки с изначальными
        val parentsChanged = pendingParents.map { it.id }.toSet() != initialParents.map { it.id }.toSet()
        val childrenChanged = pendingChildren.map { it.id }.toSet() != initialChildren.map { it.id }.toSet()

        return currentName != initialName ||
                selectedIconUri != initialIconUri ||
                parentsChanged || childrenChanged
    }

    private fun updateParentsUI(chipGroup: ChipGroup) {
        chipGroup.removeAllViews()
        pendingParents.forEach { parent ->
            val chip = createTagChip(parent) {
                pendingParents.remove(parent)
                updateParentsUI(chipGroup)
            }
            chipGroup.addView(chip)
        }
    }

    private fun updateChildrenUI(chipGroup: ChipGroup) {
        chipGroup.removeAllViews()
        pendingChildren.forEach { child ->
            val chip = createTagChip(child) {
                pendingChildren.remove(child)
                updateChildrenUI(chipGroup)
            }
            chipGroup.addView(chip)
        }
    }

    private fun createTagChip(tag: TagModel, onRemove: () -> Unit): Chip {
        return Chip(requireContext()).apply {
            text = tag.name
            isCloseIconVisible = true
            setChipBackgroundColorResource(android.R.color.white)
            setChipStrokeColorResource(R.color.green_200)
            setChipStrokeWidth(2f)
            setOnCloseIconClickListener { onRemove() }
        }
    }

    private fun showTagSelectionDialog(isForParent: Boolean) {
        viewLifecycleOwner.lifecycleScope.launch {
            val db = AppDatabase.getDatabase(requireContext())
            val allTags = db.tagDao().getAllTags().first()

            val currentIds = if (isForParent) pendingParents.map { it.id } else pendingChildren.map { it.id }

            // Исключаем себя и уже добавленных
            val availableTags = allTags.filter { tag ->
                tag.id != editTagId && !currentIds.contains(tag.id)
            }

            if (availableTags.isEmpty()) {
                Toast.makeText(requireContext(), "Нет доступных тегов", Toast.LENGTH_SHORT).show()
                return@launch
            }

            val names = availableTags.map { it.name }.toTypedArray()

            AlertDialog.Builder(requireContext())
                .setTitle("Выберите тег")
                .setItems(names) { _, which ->
                    val selectedTag = availableTags[which]
                    val model = TagModel(selectedTag.id, selectedTag.name, selectedTag.iconUri)

                    if (isForParent) {
                        pendingParents.add(model)
                        view?.findViewById<ChipGroup>(R.id.chipGroupParents)?.let { updateParentsUI(it) }
                    } else {
                        pendingChildren.add(model)
                        view?.findViewById<ChipGroup>(R.id.chipGroupChildren)?.let { updateChildrenUI(it) }
                    }
                }
                .show()
        }
    }
}