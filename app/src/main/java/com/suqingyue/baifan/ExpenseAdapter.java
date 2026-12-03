package com.suqingyue.baifan;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

/** 某个分类下消费明细的适配器:金额 + 备注,可修改/删除。 */
public class ExpenseAdapter extends RecyclerView.Adapter<ExpenseAdapter.Holder> {

    public interface Listener {
        void onEdit(Expense e);

        void onDelete(Expense e);
    }

    private final List<Expense> items = new ArrayList<>();
    private final Listener listener;

    public ExpenseAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submit(List<Expense> data) {
        items.clear();
        items.addAll(data);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_expense, parent, false);
        return new Holder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        Expense e = items.get(position);
        h.amount.setText(Dates.money(e.amount));
        // 备注为空时保留占位(INVISIBLE 而非 GONE),否则后面的编辑/删除按钮位置会左右跳动
        if (e.note == null || e.note.trim().isEmpty()) {
            h.note.setText("");
            h.note.setVisibility(View.INVISIBLE);
        } else {
            h.note.setVisibility(View.VISIBLE);
            h.note.setText(e.note);
        }
        h.edit.setOnClickListener(v -> listener.onEdit(e));
        h.delete.setOnClickListener(v -> listener.onDelete(e));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final TextView amount;
        final TextView note;
        final ImageButton edit;
        final ImageButton delete;

        Holder(@NonNull View itemView) {
            super(itemView);
            amount = itemView.findViewById(R.id.txt_amount);
            note = itemView.findViewById(R.id.txt_note);
            edit = itemView.findViewById(R.id.btn_edit);
            delete = itemView.findViewById(R.id.btn_delete);
        }
    }
}
