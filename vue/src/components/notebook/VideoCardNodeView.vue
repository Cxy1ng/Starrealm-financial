<template>
  <node-view-wrapper>
    <NotebookVideoCard
        mode="edit"
        :selected="selected"
        :platform="node.attrs.platform"
        :video-id="node.attrs.videoId"
        :page="node.attrs.page"
        :title="node.attrs.title"
        :cover="node.attrs.cover"
        @edit="handleEdit"
        @remove="deleteNode"
    />
  </node-view-wrapper>
</template>

<script setup>
import { NodeViewWrapper, nodeViewProps } from '@tiptap/vue-3'
import NotebookVideoCard from './NotebookVideoCard.vue'

const props = defineProps(nodeViewProps)

const handleEdit = () => {
  props.extension?.options?.onEdit?.(props.node.attrs, props.updateAttributes)
}
</script>
