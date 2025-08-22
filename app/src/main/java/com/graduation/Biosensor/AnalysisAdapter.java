package com.graduation.Biosensor;

import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.graduation.Biosensor.databinding.RecyclerRowBinding;

import java.util.ArrayList;

public class AnalysisAdapter extends RecyclerView.Adapter<AnalysisAdapter.AnalysisHolder> { // Recylerview da görünümü oluşturabilmek için adaptör kullanılır

    ArrayList<Analysis> analysisArrayList;

    public  AnalysisAdapter(ArrayList<Analysis> analysisArrayList){
        this.analysisArrayList = analysisArrayList;
    }

    @NonNull
    @Override
    public AnalysisHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        RecyclerRowBinding recyclerRowBinding = RecyclerRowBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
        return new  AnalysisHolder(recyclerRowBinding);
    }

    @Override
    public void onBindViewHolder(@NonNull AnalysisHolder holder, int position) {
        holder.binding.recyclerViewTextView.setText(analysisArrayList.get(position).name);
        holder.itemView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                int clickedPosition = holder.getAdapterPosition();
                if (clickedPosition != RecyclerView.NO_POSITION) {
                    Intent intent = new Intent(holder.itemView.getContext(), AnalysisActivity.class);
                    intent.putExtra("info", "old");
                    intent.putExtra("analysisId", analysisArrayList.get(clickedPosition).id);
                    holder.itemView.getContext().startActivity(intent);
                }

            }
        });
    }

    @Override
    public int getItemCount() {
        return analysisArrayList.size();
    }

    public class AnalysisHolder extends RecyclerView.ViewHolder{
        private RecyclerRowBinding binding;

        public AnalysisHolder(RecyclerRowBinding binding) {
            super(binding.getRoot()); // görüntüyü alır
            this.binding = binding;
        }
    }
}
