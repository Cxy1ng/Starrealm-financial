<template>
  <node-view-wrapper>
    <NotebookMusicCard
        mode="edit"
        :selected="selected"
        :song-id="node.attrs.songId"
        :title="node.attrs.title"
        :artist="node.attrs.artist"
        :cover="node.attrs.cover"
        @edit="handleEdit"
        @remove="deleteNode"
    />
  </node-view-wrapper>
</template>

<script setup>
import { NodeViewWrapper, nodeViewProps } from '@tiptap/vue-3'
import NotebookMusicCard from './NotebookMusicCard.vue'

const props = defineProps(nodeViewProps)

const handleEdit = () => {
  props.extension?.options?.onEdit?.(props.node.attrs, props.updateAttributes)
}
</script>
